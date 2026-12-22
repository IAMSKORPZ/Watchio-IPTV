package com.iamskorpz.watchioiptv.feature.backup

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import kotlin.io.encoding.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class BackupTransferDirection { EXPORT, IMPORT }

data class BackupTransferState(
    val active: Boolean = false,
    val direction: BackupTransferDirection? = null,
    val host: String = "",
    val port: Int = 0,
    val authorization: String = "",
    val expiresAtEpochMs: Long = 0,
    val message: String? = null,
    val error: String? = null,
)

/** One-use, short-lived, authenticated encrypted LAN transfer for encrypted .watchio files. */
class SecureBackupTransferServer(
    private val store: ManagedBackupStore,
    private val crypto: WatchioBackupCrypto = WatchioBackupCrypto(),
    private val bindAddress: InetAddress? = null,
    private val advertisedHost: () -> String = ::findLanAddress,
    private val now: () -> Long = System::currentTimeMillis,
) : AutoCloseable {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val random = SecureRandom()
    private val mutableState = MutableStateFlow(BackupTransferState())
    val state = mutableState.asStateFlow()
    private var serverSocket: ServerSocket? = null
    private var clientSocket: Socket? = null
    private var sessionJob: Job? = null
    private var activeSessionId: Long = 0L

    @Synchronized fun startExport(id: String) = start(BackupTransferDirection.EXPORT, id)
    @Synchronized fun startImport() = start(BackupTransferDirection.IMPORT, null)

    @Synchronized
    private fun start(direction: BackupTransferDirection, backupId: String?) {
        cancel("Transfer session replaced.")
        val selected = backupId?.let(store::fileForSharing)
        val token = ByteArray(TOKEN_BYTES).also(random::nextBytes)
        val listener = ServerSocket(0, 1, bindAddress).apply { soTimeout = ACCEPT_POLL_MS }
        val expiresAt = now() + SESSION_TTL_MS
        val sessionId = ++activeSessionId
        serverSocket = listener
        mutableState.value = BackupTransferState(
            active = true,
            direction = direction,
            host = advertisedHost(),
            port = listener.localPort,
            authorization = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(token),
            expiresAtEpochMs = expiresAt,
            message = if (direction == BackupTransferDirection.EXPORT) "Waiting for computer download." else "Waiting for computer upload.",
        )
        sessionJob = scope.launch {
            var attempts = 0
            try {
                while (now() < expiresAt && attempts < MAX_ATTEMPTS && isCurrentSession(sessionId)) {
                    val socket = try { listener.accept() } catch (_: SocketTimeoutException) { continue }
                    socket.use {
                        synchronized(this@SecureBackupTransferServer) {
                            if (!isCurrentSession(sessionId)) return@launch
                            clientSocket = socket
                        }
                        attempts++
                        if (handle(it, direction, selected, token, sessionId)) {
                            complete(sessionId, if (direction == BackupTransferDirection.EXPORT) "Backup transferred to computer." else "Backup received and saved inside Watchio.")
                            return@launch
                        }
                    }
                }
                fail(sessionId, if (attempts >= MAX_ATTEMPTS) "Transfer blocked after repeated invalid attempts." else "Transfer session expired.")
            } catch (_: InterruptedException) {
                // Explicit cancellation.
            } catch (_: java.net.SocketException) {
                if (isCurrentSession(sessionId)) fail(sessionId, "Transfer connection ended.")
            } catch (_: Throwable) {
                fail(sessionId, "Secure transfer failed.")
            } finally {
                token.fill(0)
                runCatching { listener.close() }
            }
        }
    }

    private fun handle(socket: Socket, direction: BackupTransferDirection, selected: java.io.File?, token: ByteArray, sessionId: Long): Boolean {
        socket.soTimeout = CLIENT_TIMEOUT_MS
        val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
        val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
        val magic = input.readInt()
        val version = input.readUnsignedByte()
        val operation = input.readUnsignedByte()
        val nonce = ByteArray(NONCE_BYTES).also(input::readFully)
        val suppliedProof = ByteArray(PROOF_BYTES).also(input::readFully)
        val expectedOperation = if (direction == BackupTransferDirection.EXPORT) OP_DOWNLOAD else OP_UPLOAD
        val header = header(magic, version, operation, nonce)
        val valid = magic == MAGIC && version == VERSION && operation == expectedOperation &&
            MessageDigest.isEqual(suppliedProof, hmac(derive(token, AUTH_LABEL), header))
        if (!valid) {
            output.writeByte(STATUS_DENIED)
            output.flush()
            return false
        }
        return if (direction == BackupTransferDirection.EXPORT) {
            val bytes = requireNotNull(selected).readBytes()
            require(bytes.size in 1..WatchioBackupCrypto.MAX_BACKUP_BYTES)
            val responseNonce = ByteArray(NONCE_BYTES).also(random::nextBytes)
            val ciphertext = crypt(Cipher.ENCRYPT_MODE, derive(token, ENCRYPTION_LABEL), responseNonce, header + responseNonce, bytes)
            output.writeByte(STATUS_OK)
            output.write(responseNonce)
            output.writeInt(ciphertext.size)
            output.write(ciphertext)
            output.flush()
            bytes.fill(0)
            true
        } else {
            val length = input.readInt()
            require(length in GCM_TAG_BYTES..(WatchioBackupCrypto.MAX_BACKUP_BYTES + GCM_TAG_BYTES))
            val ciphertext = ByteArray(length).also(input::readFully)
            val plaintext = crypt(Cipher.DECRYPT_MODE, derive(token, ENCRYPTION_LABEL), nonce, header, ciphertext)
            try {
                crypto.validateEnvelope(plaintext)
                synchronized(this) {
                    if (!isCurrentSession(sessionId)) return false
                    store.save(plaintext, "Imported-${now()}")
                }
            } finally {
                plaintext.fill(0)
            }
            output.writeByte(STATUS_OK)
            output.flush()
            true
        }
    }

    @Synchronized fun cancel(message: String = "Transfer cancelled.") {
        activeSessionId++
        runCatching { clientSocket?.close() }
        clientSocket = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        sessionJob?.cancel()
        sessionJob = null
        if (mutableState.value.active) mutableState.value = BackupTransferState(message = message)
    }

    @Synchronized
    private fun isCurrentSession(sessionId: Long): Boolean = activeSessionId == sessionId && mutableState.value.active

    @Synchronized
    private fun complete(sessionId: Long, message: String) {
        if (activeSessionId == sessionId) mutableState.value = BackupTransferState(message = message)
    }

    @Synchronized
    private fun fail(sessionId: Long, message: String) {
        if (activeSessionId == sessionId && mutableState.value.active) {
            mutableState.value = BackupTransferState(error = message)
        }
    }

    override fun close() {
        cancel()
        scope.cancel()
    }

    companion object {
        const val MAGIC = 0x57425431
        const val VERSION = 1
        const val OP_DOWNLOAD = 1
        const val OP_UPLOAD = 2
        const val STATUS_OK = 0
        const val STATUS_DENIED = 1
        const val TOKEN_BYTES = 32
        const val NONCE_BYTES = 12
        const val PROOF_BYTES = 32
        const val GCM_TAG_BYTES = 16
        const val SESSION_TTL_MS = 5 * 60 * 1000L
        const val MAX_ATTEMPTS = 8
        const val ACCEPT_POLL_MS = 1_000
        const val CLIENT_TIMEOUT_MS = 15_000
        private val AUTH_LABEL = "Watchio transfer authentication v1".encodeToByteArray()
        private val ENCRYPTION_LABEL = "Watchio transfer encryption v1".encodeToByteArray()

        internal fun header(magic: Int, version: Int, operation: Int, nonce: ByteArray): ByteArray =
            ByteBuffer.allocate(6 + nonce.size).putInt(magic).put(version.toByte()).put(operation.toByte()).put(nonce).array()

        internal fun derive(token: ByteArray, label: ByteArray): ByteArray = hmac(token, label)

        internal fun hmac(key: ByteArray, value: ByteArray): ByteArray = Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(key, "HmacSHA256"))
            doFinal(value)
        }

        internal fun crypt(mode: Int, key: ByteArray, nonce: ByteArray, aad: ByteArray, value: ByteArray): ByteArray =
            Cipher.getInstance("AES/GCM/NoPadding").run {
                init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
                updateAAD(aad)
                doFinal(value)
            }

        private fun findLanAddress(): String = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .asSequence().filterNot { it.isLoopback || !it.isUp }
            .flatMap { it.inetAddresses?.toList().orEmpty().asSequence() }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { it.isSiteLocalAddress }?.hostAddress ?: "Unavailable"
    }
}

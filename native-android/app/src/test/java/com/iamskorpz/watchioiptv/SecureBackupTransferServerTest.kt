package com.iamskorpz.watchioiptv

import com.iamskorpz.watchioiptv.feature.backup.BackupTransferDirection
import com.iamskorpz.watchioiptv.feature.backup.ManagedBackupStore
import com.iamskorpz.watchioiptv.feature.backup.SecureBackupTransferServer
import com.iamskorpz.watchioiptv.feature.backup.WatchioBackupCrypto
import com.iamskorpz.watchioiptv.feature.backup.WatchioBackupPayload
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.util.Base64
import javax.crypto.Cipher
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SecureBackupTransferServerTest {
    @get:Rule val temporaryFolder = TemporaryFolder()
    private val loopback = InetAddress.getLoopbackAddress()

    @Test fun exportIsAuthenticatedEncryptedAndSingleUse() {
        val store = ManagedBackupStore(temporaryFolder.newFolder("export"))
        val expected = "encrypted-watchio-envelope".encodeToByteArray()
        val backup = store.save(expected, "Backup")
        val server = server(store)
        try {
            server.startExport(backup.id)
            val session = server.state.value
            assertEquals(BackupTransferDirection.EXPORT, session.direction)

            val received = download(session.port, session.authorization)

            assertArrayEquals(expected, received)
            awaitStopped(server)
            assertFalse(server.state.value.active)
            assertTrue(runCatching { download(session.port, session.authorization) }.isFailure)
        } finally { server.close() }
    }

    @Test fun importRejectsInvalidAuthorizationThenAcceptsValidEncryptedBackup() {
        val store = ManagedBackupStore(temporaryFolder.newFolder("import"))
        val encrypted = WatchioBackupCrypto().encrypt(payload(), "strong-test-password".toCharArray())
        val server = server(store)
        try {
            server.startImport()
            val session = server.state.value
            assertEquals(SecureBackupTransferServer.STATUS_DENIED, deniedUpload(session.port))
            upload(session.port, session.authorization, encrypted)

            awaitStopped(server)
            assertArrayEquals(encrypted, store.read(store.list().single().id))
        } finally { server.close() }
    }

    @Test fun importRejectsMalformedBackupWithoutSavingIt() {
        val store = ManagedBackupStore(temporaryFolder.newFolder("invalid"))
        val server = server(store)
        try {
            server.startImport()
            val session = server.state.value
            assertTrue(runCatching { upload(session.port, session.authorization, "not-a-backup".encodeToByteArray()) }.isFailure)
            assertTrue(store.list().isEmpty())
        } finally { server.close() }
    }

    @Test fun replacingImportInvalidatesOldConnectionAndPreservesNewSession() {
        val store = ManagedBackupStore(temporaryFolder.newFolder("replacement"))
        val encrypted = WatchioBackupCrypto().encrypt(payload(), "strong-test-password".toCharArray())
        val server = server(store)
        try {
            server.startImport()
            val oldSession = server.state.value
            Socket(loopback, oldSession.port).use { oldClient ->
                oldClient.soTimeout = 5_000
                oldClient.getOutputStream().write(0)
                server.startImport()
                val replacement = server.state.value
                assertTrue(replacement.active)
                assertTrue(runCatching { DataInputStream(oldClient.getInputStream()).readUnsignedByte() }.isFailure)
                assertTrue(store.list().isEmpty())
                assertEquals(replacement, server.state.value)
                upload(replacement.port, replacement.authorization, encrypted)
                awaitStopped(server)
                assertArrayEquals(encrypted, store.read(store.list().single().id))
            }
        } finally { server.close() }
    }

    private fun server(store: ManagedBackupStore) = SecureBackupTransferServer(
        store = store,
        bindAddress = loopback,
        advertisedHost = { "127.0.0.1" },
    )

    private fun download(port: Int, authorization: String): ByteArray {
        val token = Base64.getUrlDecoder().decode(authorization)
        val nonce = ByteArray(12) { it.toByte() }
        val header = SecureBackupTransferServer.header(
            SecureBackupTransferServer.MAGIC, SecureBackupTransferServer.VERSION,
            SecureBackupTransferServer.OP_DOWNLOAD, nonce,
        )
        Socket(loopback, port).use { socket ->
            val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
            val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
            output.write(header)
            output.write(SecureBackupTransferServer.hmac(SecureBackupTransferServer.derive(token, "Watchio transfer authentication v1".encodeToByteArray()), header))
            output.flush()
            assertEquals(SecureBackupTransferServer.STATUS_OK, input.readUnsignedByte())
            val responseNonce = ByteArray(12).also(input::readFully)
            val ciphertext = ByteArray(input.readInt()).also(input::readFully)
            return SecureBackupTransferServer.crypt(
                Cipher.DECRYPT_MODE,
                SecureBackupTransferServer.derive(token, "Watchio transfer encryption v1".encodeToByteArray()),
                responseNonce, header + responseNonce, ciphertext,
            )
        }
    }

    private fun upload(port: Int, authorization: String, plaintext: ByteArray) {
        val token = Base64.getUrlDecoder().decode(authorization)
        val nonce = ByteArray(12) { (it + 1).toByte() }
        val header = SecureBackupTransferServer.header(
            SecureBackupTransferServer.MAGIC, SecureBackupTransferServer.VERSION,
            SecureBackupTransferServer.OP_UPLOAD, nonce,
        )
        val ciphertext = SecureBackupTransferServer.crypt(
            Cipher.ENCRYPT_MODE,
            SecureBackupTransferServer.derive(token, "Watchio transfer encryption v1".encodeToByteArray()),
            nonce, header, plaintext,
        )
        Socket(loopback, port).use { socket ->
            val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
            val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
            output.write(header)
            output.write(SecureBackupTransferServer.hmac(SecureBackupTransferServer.derive(token, "Watchio transfer authentication v1".encodeToByteArray()), header))
            output.writeInt(ciphertext.size)
            output.write(ciphertext)
            output.flush()
            assertEquals(SecureBackupTransferServer.STATUS_OK, input.readUnsignedByte())
        }
    }

    private fun deniedUpload(port: Int): Int {
        val nonce = ByteArray(12)
        val header = SecureBackupTransferServer.header(
            SecureBackupTransferServer.MAGIC, SecureBackupTransferServer.VERSION,
            SecureBackupTransferServer.OP_UPLOAD, nonce,
        )
        Socket(loopback, port).use { socket ->
            val output = DataOutputStream(socket.getOutputStream())
            val input = DataInputStream(socket.getInputStream())
            output.write(header)
            output.write(ByteArray(32))
            output.flush()
            return input.readUnsignedByte()
        }
    }

    private fun awaitStopped(server: SecureBackupTransferServer) {
        repeat(100) {
            if (!server.state.value.active) return
            Thread.sleep(10)
        }
        error("Transfer session did not stop.")
    }

    private fun payload() = WatchioBackupPayload(
        applicationVersion = "test", databaseSchemaVersion = 10, createdAtEpochMs = 1,
        includedCategories = emptyList(), excludedCategories = emptyList(), providers = emptyList(),
        favorites = emptyList(), history = emptyList(), epgSources = emptyList(), dataStore = emptyMap(),
        sharedPreferences = emptyMap(), encryptedCredentials = emptyMap(),
    )
}

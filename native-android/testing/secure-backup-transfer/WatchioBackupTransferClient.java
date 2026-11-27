import java.io.*;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.security.*;
import java.util.Base64;
import javax.crypto.*;
import javax.crypto.spec.*;

/** Reference computer client for Watchio's one-use authenticated encrypted backup transfer. */
public final class WatchioBackupTransferClient {
    private static final int MAGIC = 0x57425431, VERSION = 1, DOWNLOAD = 1, UPLOAD = 2;
    private static final int MAX_BACKUP_BYTES = 32 * 1024 * 1024;
    private static final byte[] AUTH_LABEL = "Watchio transfer authentication v1".getBytes(java.nio.charset.StandardCharsets.UTF_8);
    private static final byte[] ENCRYPTION_LABEL = "Watchio transfer encryption v1".getBytes(java.nio.charset.StandardCharsets.UTF_8);

    public static void main(String[] args) throws Exception {
        if (args.length != 6 || !(args[0].equals("download") || args[0].equals("upload"))) {
            throw new IllegalArgumentException("Usage: download|upload HOST PORT AUTHORIZATION --file PATH");
        }
        String operationName = args[0], host = args[1], authorization = args[3];
        int port = Integer.parseInt(args[2]);
        if (!args[4].equals("--file")) throw new IllegalArgumentException("Expected --file.");
        Path file = Path.of(args[5]);
        byte[] token = Base64.getUrlDecoder().decode(authorization);
        if (token.length != 32) throw new SecurityException("Invalid authorization.");
        try {
            transfer(operationName.equals("download") ? DOWNLOAD : UPLOAD, host, port, token, file);
        } finally {
            java.util.Arrays.fill(token, (byte) 0);
        }
    }

    private static void transfer(int operation, String host, int port, byte[] token, Path file) throws Exception {
        byte[] nonce = new byte[12]; new SecureRandom().nextBytes(nonce);
        byte[] header = ByteBuffer.allocate(18).putInt(MAGIC).put((byte) VERSION).put((byte) operation).put(nonce).array();
        try (Socket socket = new Socket(host, port)) {
            socket.setSoTimeout(15_000);
            DataOutputStream out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
            DataInputStream in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
            out.write(header);
            out.write(hmac(derive(token, AUTH_LABEL), header));
            if (operation == UPLOAD) {
                byte[] plaintext = Files.readAllBytes(file);
                if (plaintext.length < 1 || plaintext.length > MAX_BACKUP_BYTES) throw new IOException("Backup file is empty or too large.");
                byte[] ciphertext = crypt(Cipher.ENCRYPT_MODE, derive(token, ENCRYPTION_LABEL), nonce, header, plaintext);
                out.writeInt(ciphertext.length); out.write(ciphertext); out.flush();
                java.util.Arrays.fill(plaintext, (byte) 0);
                if (in.readUnsignedByte() != 0) throw new SecurityException("Transfer denied.");
            } else {
                out.flush();
                if (in.readUnsignedByte() != 0) throw new SecurityException("Transfer denied.");
                byte[] responseNonce = in.readNBytes(12);
                if (responseNonce.length != 12) throw new EOFException("Truncated transfer response.");
                int length = in.readInt();
                if (length < 16 || length > MAX_BACKUP_BYTES + 16) throw new IOException("Invalid transfer size.");
                byte[] ciphertext = in.readNBytes(length);
                if (ciphertext.length != length) throw new EOFException("Truncated transfer response.");
                byte[] plaintext = crypt(Cipher.DECRYPT_MODE, derive(token, ENCRYPTION_LABEL), responseNonce, concat(header, responseNonce), ciphertext);
                Files.write(file, plaintext, StandardOpenOption.CREATE_NEW);
                java.util.Arrays.fill(plaintext, (byte) 0);
            }
        }
        byte[] bytes = Files.readAllBytes(file);
        System.out.println("PASS bytes=" + bytes.length + " sha256=" + hex(MessageDigest.getInstance("SHA-256").digest(bytes)));
    }

    private static byte[] derive(byte[] token, byte[] label) throws Exception { return hmac(token, label); }
    private static byte[] hmac(byte[] key, byte[] value) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256"); mac.init(new SecretKeySpec(key, "HmacSHA256")); return mac.doFinal(value);
    }
    private static byte[] crypt(int mode, byte[] key, byte[] nonce, byte[] aad, byte[] value) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
        cipher.updateAAD(aad); return cipher.doFinal(value);
    }
    private static byte[] concat(byte[] a, byte[] b) {
        byte[] result = new byte[a.length + b.length]; System.arraycopy(a, 0, result, 0, a.length); System.arraycopy(b, 0, result, a.length, b.length); return result;
    }
    private static String hex(byte[] bytes) {
        StringBuilder value = new StringBuilder(); for (byte b : bytes) value.append(String.format("%02x", b)); return value.toString();
    }
}

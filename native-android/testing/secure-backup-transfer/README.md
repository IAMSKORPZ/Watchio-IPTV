# Secure backup transfer reference client

Watchio creates a one-use five-minute LAN session. The 256-bit authorization value never contains the backup password.

Compile:

```powershell
javac WatchioBackupTransferClient.java
```

Download from Watchio:

```powershell
java WatchioBackupTransferClient download TV_ADDRESS PORT AUTHORIZATION --file Watchio.watchio
```

Upload to Watchio:

```powershell
java WatchioBackupTransferClient upload TV_ADDRESS PORT AUTHORIZATION --file Watchio.watchio
```

The protocol authenticates each request with HMAC-SHA256 and encrypts each transferred file with AES-256-GCM. Sessions accept one transfer, expire after five minutes, allow at most eight attempts, enforce the 32 MiB backup limit, expose no directory listing, and never transmit a backup password.

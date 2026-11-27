# Watchio original synthetic media

This harness generates test patterns, tones, subtitles, HLS playlists, a channel logo, M3U, and current XMLTV data. It contains no provider data or copyrighted programmes.

Generate files outside the repository:

```powershell
.\generate-fixtures.ps1 -Ffmpeg C:\path\ffmpeg.exe -Ffprobe C:\path\ffprobe.exe -OutputDirectory C:\temp\watchio-media
```

Serve them on loopback only:

```powershell
python .\fixture-server.py --port 18090 --directory C:\temp\watchio-media
```

For an authorised Android device, map only the required port with `adb reverse tcp:18090 tcp:18090`. Remove the mapping after testing.

Generated media is evidence, not source. Do not commit generated binaries.

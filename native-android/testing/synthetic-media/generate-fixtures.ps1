param(
    [Parameter(Mandatory = $true)][string]$Ffmpeg,
    [Parameter(Mandatory = $true)][string]$Ffprobe,
    [Parameter(Mandatory = $true)][string]$OutputDirectory
)

$ErrorActionPreference = 'Stop'
$output = [System.IO.Path]::GetFullPath($OutputDirectory)
New-Item -ItemType Directory -Path $output -Force | Out-Null

function Invoke-Tool([string]$Tool, [string[]]$Arguments) {
    & $Tool @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Tool failed with exit code $LASTEXITCODE" }
}

$base = Join-Path $output 'watchio-h264-aac.mp4'
Invoke-Tool $Ffmpeg @(
    '-hide_banner', '-loglevel', 'error', '-y',
    '-f', 'lavfi', '-i', 'testsrc2=size=1280x720:rate=30',
    '-f', 'lavfi', '-i', 'sine=frequency=440:sample_rate=48000',
    '-t', '12', '-shortest', '-c:v', 'libx264', '-preset', 'veryfast',
    '-pix_fmt', 'yuv420p', '-g', '60', '-c:a', 'aac', '-b:a', '128k',
    '-metadata', 'title=Watchio original synthetic test pattern', $base
)

Invoke-Tool $Ffmpeg @(
    '-hide_banner', '-loglevel', 'error', '-y', '-i', $base, '-c', 'copy',
    '-bsf:v', 'h264_mp4toannexb', '-f', 'mpegts', (Join-Path $output 'watchio-h264-aac.ts')
)

$vod = Join-Path $output 'hls-vod'
$live = Join-Path $output 'hls-live-style'
New-Item -ItemType Directory -Path $vod, $live -Force | Out-Null
Invoke-Tool $Ffmpeg @(
    '-hide_banner', '-loglevel', 'error', '-y', '-i', $base, '-c', 'copy',
    '-hls_time', '3', '-hls_playlist_type', 'vod', '-hls_segment_filename',
    (Join-Path $vod 'segment-%03d.ts'), (Join-Path $vod 'index.m3u8')
)
Invoke-Tool $Ffmpeg @(
    '-hide_banner', '-loglevel', 'error', '-y', '-i', $base, '-c', 'copy',
    '-hls_time', '3', '-hls_playlist_type', 'event', '-hls_list_size', '4',
    '-hls_segment_filename', (Join-Path $live 'segment-%03d.ts'), (Join-Path $live 'index.m3u8')
)

Invoke-Tool $Ffmpeg @(
    '-hide_banner', '-loglevel', 'error', '-y', '-i', $base,
    '-f', 'lavfi', '-i', 'sine=frequency=660:sample_rate=48000',
    '-map', '0:v:0', '-map', '0:a:0', '-map', '1:a:0', '-t', '12',
    '-c:v', 'copy', '-c:a', 'aac', '-b:a', '128k',
    '-metadata:s:a:0', 'language=eng', '-metadata:s:a:0', 'title=Tone 440 Hz',
    '-metadata:s:a:1', 'language=spa', '-metadata:s:a:1', 'title=Tone 660 Hz',
    '-shortest', (Join-Path $output 'watchio-multi-audio.mp4')
)

$subtitle = Join-Path $output 'watchio-original.srt'
@'
1
00:00:01,000 --> 00:00:04,000
Watchio original synthetic subtitle

2
00:00:05,000 --> 00:00:09,000
No copyrighted media or provider data
'@ | Set-Content -LiteralPath $subtitle -Encoding utf8
Invoke-Tool $Ffmpeg @(
    '-hide_banner', '-loglevel', 'error', '-y', '-i', $base, '-i', $subtitle,
    '-map', '0:v:0', '-map', '0:a:0', '-map', '1:0', '-c:v', 'copy', '-c:a', 'copy',
    '-c:s', 'mov_text', '-metadata:s:s:0', 'language=eng', (Join-Path $output 'watchio-subtitles.mp4')
)

Invoke-Tool $Ffmpeg @(
    '-hide_banner', '-loglevel', 'error', '-y', '-f', 'lavfi',
    '-i', 'color=c=0xFF2D8D:s=512x288', '-vf', 'drawbox=x=36:y=36:w=440:h=216:color=white:t=12',
    '-frames:v', '1', '-update', '1', (Join-Path $output 'watchio-channel-logo.png')
)

$hevc = Join-Path $output 'watchio-hevc-aac.mp4'
try {
    Invoke-Tool $Ffmpeg @(
        '-hide_banner', '-loglevel', 'error', '-y', '-f', 'lavfi',
        '-i', 'testsrc2=size=1280x720:rate=30', '-f', 'lavfi',
        '-i', 'sine=frequency=880:sample_rate=48000', '-t', '8', '-shortest',
        '-c:v', 'libx265', '-preset', 'ultrafast', '-pix_fmt', 'yuv420p',
        '-tag:v', 'hvc1', '-c:a', 'aac', '-b:a', '128k', $hevc
    )
} catch {
    Write-Warning "Optional HEVC fixture unavailable: $($_.Exception.Message)"
    Remove-Item -LiteralPath $hevc -Force -ErrorAction SilentlyContinue
}

$probeRows = foreach ($file in Get-ChildItem -LiteralPath $output -File -Recurse | Where-Object Extension -In '.mp4', '.ts') {
    $probe = & $Ffprobe -v error -show_entries 'format=format_name,duration:stream=index,codec_name,codec_type,width,height,channels' -of json $file.FullName | ConvertFrom-Json
    [pscustomobject]@{
        file = $file.FullName.Substring($output.Length + 1).Replace('\', '/')
        bytes = $file.Length
        sha256 = (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash
        format = $probe.format.format_name
        duration = $probe.format.duration
        streams = $probe.streams
    }
}
$probeRows | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath (Join-Path $output 'fixture-manifest.json') -Encoding utf8

Write-Output "Generated $($probeRows.Count) probed fixtures in $output"

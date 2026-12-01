#!/usr/bin/env python3
"""Loopback-only server for original Watchio media, M3U and current XMLTV fixtures."""

import argparse
import datetime as dt
import html
import mimetypes
import os
import re
import time
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import unquote, urlparse


class Handler(SimpleHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, fmt, *args):
        print(f"method={self.command} path={self.path.split('?', 1)[0]} status={args[1]}", flush=True)

    def do_GET(self):
        path = self.path.split("?", 1)[0]
        if path == "/acceptance.m3u":
            self.send_text(self.acceptance_playlist(), "audio/x-mpegurl")
            return
        if path == "/http-500.ts":
            self.send_error(500)
            return
        if path == "/interrupted.ts":
            self.send_interrupted("watchio-h264-aac.ts")
            return
        if path == "/hls-interrupted/index.m3u8":
            self.send_fault_playlist("/interrupted-segment.ts")
            return
        if path == "/interrupted-segment.ts":
            self.send_interrupted("hls-live-style/segment-003.ts")
            return
        if path == "/hls-missing/index.m3u8":
            self.send_fault_playlist("/missing-segment.ts")
            return
        if path == "/playlist.m3u":
            self.send_text(self.playlist(), "audio/x-mpegurl")
            return
        if self.path.split("?", 1)[0] == "/epg.xml":
            self.send_text(self.epg(), "application/xml")
            return
        if self.headers.get("Range"):
            self.send_range()
            return
        super().do_GET()

    def send_interrupted(self, filename):
        target = Path(filename)
        size = target.stat().st_size
        partial = max(1, (size * 3) // 4)
        self.send_response(200)
        self.send_header("Content-Type", "video/mp2t")
        self.send_header("Content-Length", str(size))
        self.end_headers()
        with target.open("rb") as source:
            remaining = partial
            while remaining:
                chunk = source.read(min(32 * 1024, remaining))
                if not chunk:
                    break
                self.wfile.write(chunk)
                self.wfile.flush()
                remaining -= len(chunk)
                time.sleep(0.05)
        self.close_connection = True

    def send_fault_playlist(self, final_segment):
        source = Path("hls-live-style/index.m3u8").read_text(encoding="utf-8")
        segments = [line for line in source.splitlines() if line and not line.startswith("#")]
        if segments:
            source = source.replace(segments[-1], final_segment, 1)
        source = "\n".join(
            line if not line or line.startswith("#") or line.startswith("/")
            else f"/hls-live-style/{line}"
            for line in source.splitlines()
        ) + "\n"
        self.send_text(source, "application/vnd.apple.mpegurl")

    def send_range(self):
        relative = unquote(urlparse(self.path).path).lstrip("/")
        root = Path.cwd().resolve()
        target = (root / relative).resolve()
        if target.parent != root and root not in target.parents:
            self.send_error(403)
            return
        if not target.is_file():
            self.send_error(404)
            return
        match = re.fullmatch(r"bytes=(\d+)-(\d*)", self.headers["Range"].strip())
        if not match:
            self.send_error(416)
            return
        size = target.stat().st_size
        start = int(match.group(1))
        end = min(int(match.group(2)) if match.group(2) else size - 1, size - 1)
        if start >= size or end < start:
            self.send_response(416)
            self.send_header("Content-Range", f"bytes */{size}")
            self.end_headers()
            return
        length = end - start + 1
        self.send_response(206)
        self.send_header("Content-Type", mimetypes.guess_type(target.name)[0] or "application/octet-stream")
        self.send_header("Accept-Ranges", "bytes")
        self.send_header("Content-Range", f"bytes {start}-{end}/{size}")
        self.send_header("Content-Length", str(length))
        self.end_headers()
        with target.open("rb") as source:
            source.seek(start)
            remaining = length
            while remaining:
                chunk = source.read(min(64 * 1024, remaining))
                if not chunk:
                    break
                self.wfile.write(chunk)
                remaining -= len(chunk)

    def send_text(self, value, content_type):
        body = value.encode("utf-8")
        self.send_response(200)
        self.send_header("Content-Type", f"{content_type}; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def playlist(self):
        base = f"http://127.0.0.1:{self.server.server_port}"
        return "\n".join((
            "#EXTM3U x-tvg-url=\"%s/epg.xml\"" % base,
            '#EXTINF:-1 tvg-id="watchio.synthetic.1" tvg-name="Watchio Synthetic One" tvg-logo="%s/watchio-channel-logo.png" group-title="Watchio Synthetic",Watchio Synthetic One' % base,
            f"{base}/watchio-h264-aac.ts",
            '#EXTINF:-1 tvg-id="watchio.synthetic.2" tvg-name="Watchio Synthetic HLS" tvg-logo="%s/watchio-channel-logo.png" group-title="Watchio Synthetic",Watchio Synthetic HLS' % base,
            f"{base}/hls-live-style/index.m3u8",
            "",
        ))

    def acceptance_playlist(self):
        base = f"http://127.0.0.1:{self.server.server_port}"
        channels = (
            ("500", "Synthetic HTTP 500", f"{base}/http-500.ts"),
            ("interrupt", "Synthetic Interrupted", f"{base}/hls-interrupted/index.m3u8"),
            ("missing", "Synthetic Missing HLS", f"{base}/hls-missing/index.m3u8"),
            ("ts", "Synthetic Valid TS", f"{base}/watchio-h264-aac.ts"),
            ("hls", "Synthetic Valid HLS", f"{base}/hls-live-style/index.m3u8"),
        )
        lines = ["#EXTM3U"]
        for channel_id, name, url in channels:
            lines.extend((
                f'#EXTINF:-1 tvg-id="watchio.acceptance.{channel_id}" group-title="Acceptance",{name}',
                url,
            ))
        lines.append("")
        return "\n".join(lines)

    def epg(self):
        now = dt.datetime.now(dt.timezone.utc).replace(minute=0, second=0, microsecond=0)
        programmes = []
        for channel in ("watchio.synthetic.1", "watchio.synthetic.2"):
            for offset, title in ((-1, "Synthetic Previous"), (0, "Synthetic Now"), (1, "Synthetic Next"), (2, "Synthetic Later")):
                start = now + dt.timedelta(hours=offset)
                stop = start + dt.timedelta(hours=1)
                stamp = lambda value: value.strftime("%Y%m%d%H%M%S +0000")
                programmes.append(
                    f'<programme start="{stamp(start)}" stop="{stamp(stop)}" channel="{channel}">'
                    f'<title lang="en">{html.escape(title)}</title><desc lang="en">Original Watchio synthetic EPG fixture.</desc></programme>'
                )
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?><tv>" + "".join((
            '<channel id="watchio.synthetic.1"><display-name>Watchio Synthetic One</display-name></channel>',
            '<channel id="watchio.synthetic.2"><display-name>Watchio Synthetic HLS</display-name></channel>',
            *programmes,
        )) + "</tv>"


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--port", type=int, required=True)
    parser.add_argument("--directory", type=Path, required=True)
    args = parser.parse_args()
    root = args.directory.resolve(strict=True)
    os.chdir(root)
    server = ThreadingHTTPServer(("127.0.0.1", args.port), Handler)
    print(f"READY port={args.port} root={root}", flush=True)
    server.serve_forever()


if __name__ == "__main__":
    main()

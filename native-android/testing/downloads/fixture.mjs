import { createServer } from 'node:http';
import { mkdtemp, open, rmdir, stat, unlink, writeFile } from 'node:fs/promises';
import { createReadStream, createWriteStream } from 'node:fs';
import { createHash } from 'node:crypto';
import { pipeline } from 'node:stream/promises';
import { Readable } from 'node:stream';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import assert from 'node:assert/strict';

const [command, file, mode = 'normal'] = process.argv.slice(2);
const modes = ['normal', 'slow', 'ignore-range', 'changed', 'bad-range', 'truncated', 'auth', 'temporary'];
if (!modes.includes(mode)) throw new Error('Unsupported fixture mode');
const sampleSize = 16 * 1024 * 1024;
const sample = command === 'benchmark' ? Buffer.alloc(sampleSize, 42) : null;
if (!sample && (command !== 'serve' || !file)) throw new Error('Use benchmark or serve <fixture.mp4> [mode]');
const size = sample ? sample.length : (await stat(file)).size;
const hash = createHash('sha256');
if (sample) hash.update(sample);
else for await (const chunk of createReadStream(file)) hash.update(chunk);
const digest = hash.digest('hex');
let requests = 0;
const server = createServer(async (req, res) => {
  if (req.url !== '/watchio-offline-fixture.mp4') return res.writeHead(404).end();
  requests++;
  if (mode === 'auth') return res.writeHead(401).end();
  if (mode === 'temporary' && requests === 1) return res.writeHead(503).end();
  const tag = '"' + digest + (mode === 'changed' ? '-replacement' : '') + '"';
  const range = /^bytes=(\d+)-(\d*)$/.exec(req.headers.range ?? '');
  const ranged = range && mode !== 'ignore-range' && (!req.headers['if-range'] || req.headers['if-range'] === tag);
  const start = ranged ? Number(range[1]) : 0;
  const end = ranged && range[2] ? Math.min(Number(range[2]), size - 1) : size - 1;
  if (start >= size || end < start) return res.writeHead(416, { 'Content-Range': 'bytes */' + size }).end();
  const length = end - start + 1;
  const headers = { ETag: tag, 'Accept-Ranges': 'bytes', 'Content-Length': length, 'Content-Type': 'video/mp4' };
  if (ranged) headers['Content-Range'] = 'bytes ' + (mode === 'bad-range' ? start + 1 : start) + '-' + end + '/' + size;
  res.writeHead(ranged ? 206 : 200, headers);
  try {
    if (sample) {
      res.end(sample.subarray(start, end + 1));
    } else if (mode === 'slow' || mode === 'truncated') {
      const handle = await open(file);
      try {
        const block = Buffer.alloc(64 * 1024);
        for (let position = start; position <= end && !res.destroyed;) {
          const count = Math.min(block.length, end - position + 1);
          const { bytesRead } = await handle.read(block, 0, count, position);
          if (bytesRead === 0) break;
          res.write(block.subarray(0, bytesRead));
          position += bytesRead;
          if (mode === 'truncated' && position - start >= 256 * 1024) return res.destroy();
          await new Promise(resolve => setTimeout(resolve, 20));
        }
        res.end();
      } finally {
        await handle.close();
      }
    } else {
      await pipeline(createReadStream(file, { start, end }), res);
    }
  } catch {
    res.destroy();
  }
});
await new Promise(resolve => server.listen(sample ? 0 : 18765, '127.0.0.1', resolve));
const url = 'http://127.0.0.1:' + server.address().port + '/watchio-offline-fixture.mp4';
if (!sample) {
  console.log('Fixture ready on loopback, mode=' + mode);
} else {
  const directory = await mkdtemp(join(tmpdir(), "watchio-download-benchmark-"));
  const target = join(directory, "fixture.partial");
  try {
    const retained = 4 * 1024 * 1024;
    for (const [name, headers] of [
      ['full restart comparison', {}],
      ['validated range', { Range: 'bytes=' + retained + '-', 'If-Range': '"' + digest + '"' }],
      ['changed validator', { Range: 'bytes=' + retained + '-', 'If-Range': '"old"' }],
    ]) {
      const resuming = name === "validated range";
      if (resuming) await writeFile(target, sample.subarray(0, retained));
      const start = performance.now();
      const response = await fetch(url, { headers });
      if (name === 'changed validator') {
        assert.equal(response.status, 200);
        await response.body.cancel();
        console.log(JSON.stringify({ name, status: response.status, admittedBytes: 0 }));
        continue;
      }
      const expected = name === 'validated range' ? size - retained : size;
      assert.equal(response.status, name === 'validated range' ? 206 : 200);
      await pipeline(Readable.fromWeb(response.body), createWriteStream(target, { flags: resuming ? 'a' : 'w' }));
      const elapsedMs = performance.now() - start;
      const publishedBytes = (await stat(target)).size;
      const bytes = publishedBytes - (resuming ? retained : 0);
      assert.equal(bytes, expected);
      assert.equal(publishedBytes, size);
      console.log(JSON.stringify({ name, requests: 1, bytes, publishedBytes, elapsedMs }));
    }
  } finally {
    server.closeAllConnections();
    server.close();
    await unlink(target).catch(error => { if (error.code !== "ENOENT") throw error; });
    await rmdir(directory);
  }
}

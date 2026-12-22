const { DatabaseSync } = require('node:sqlite');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const app = path.resolve(__dirname, '../../app');
const schema = JSON.parse(fs.readFileSync(path.join(app, 'schemas/com.iamskorpz.watchioiptv.core.database.WatchioDatabase/10.json'))).database;
const source = fs.readFileSync(path.join(app, 'src/main/java/com/iamskorpz/watchioiptv/core/database/CatalogDaos.kt'), 'utf8');
const mode = process.argv[2] ?? 'before';
const columns = schema.entities.find(entity => entity.tableName === 'm3u_items').fields.map(field => field.columnName);
const compareHttp = mode === 'sync-http';
const allSizes = process.argv.slice(3).map(Number);
const sizes = allSizes.length ? allSizes : [10000, 100000, 250000, 500000];
function statements(db) {
    const insert = 'INSERT OR REPLACE INTO m3u_items VALUES (' + columns.map(() => '?').join(',') + ')';
    if (mode === 'before') {
        return {
            apply() {
                const prior = db.prepare("SELECT * FROM m3u_items WHERE providerId='fixture' AND contentType='live' ORDER BY playlistOrder,name").all();
                const next = db.prepare("SELECT * FROM m3u_import_items WHERE sessionId='batch' AND contentType='live' ORDER BY playlistOrder,name").all();
                const matched = prior.length === next.length && next.every((row, i) =>
                    columns.every(col => col.endsWith('EpochMs') || row[col] === prior[i][col]));
                const peak = process.memoryUsage().heapUsed;
                const changes = db.prepare("DELETE FROM m3u_items WHERE providerId='fixture'").run().changes;
                const page = db.prepare("SELECT * FROM m3u_import_items WHERE sessionId='batch' ORDER BY playlistOrder LIMIT 1000 OFFSET ?");
                const write = db.prepare(insert);
                let written = 0;
                for (let offset = 0;; offset += 1000) {
                    const rows = page.all(offset);
                    if (!rows.length) break;
                    for (const row of rows) write.run(...columns.map(column => row[column]));
                    written += rows.length;
                }
                return { writes: written + changes, heapMiB: peak / 1048576, matched };
            },
        };
    }
    function query(method) {
        const declaration = new RegExp('@Query\\("""([\\s\\S]*?)"""\\)\\s*suspend fun ' + method + '\\(');
        const sql = declaration.exec(source)[1].split('@Query("""').at(-1);
        return db.prepare(sql);
    }
    const deletes = query('deleteMissingStagedItems');
    const updates = query('upsertChangedStagedItems');
    return {
        apply() {
            const params = { providerId: 'fixture', sessionId: 'batch', contentType: 'live' };
            const writes = deletes.run(params).changes + updates.run(params).changes;
            return { writes, heapMiB: process.memoryUsage().heapUsed / 1048576 };
        },
    };
}
async function benchmark() {
for (const rows of sizes) {
    const db = new DatabaseSync(':memory:');
    for (const entity of schema.entities.filter(entity => ['providers','m3u_items','m3u_import_items'].includes(entity.tableName))) {
        db.exec(entity.createSql.replaceAll('${TABLE_NAME}', entity.tableName));
        for (const index of entity.indices ?? []) db.exec(index.createSql.replaceAll('${TABLE_NAME}', entity.tableName));
    }
    db.exec("INSERT INTO providers VALUES ('fixture','Synthetic','m3u_url','https://fixture.invalid',1,1,NULL,1)");
    db.exec("INSERT INTO providers VALUES ('other','Other','m3u_url','https://fixture.invalid',1,1,NULL,1)");
    const staged = db.prepare('INSERT OR REPLACE INTO m3u_import_items VALUES (' + ['sessionId', ...columns].map(() => '?').join(',') + ')');
    function seed(edit) {
        db.exec('DELETE FROM m3u_import_items; BEGIN;');
        for (let i = 0; i < rows + (edit ? 1 : 0); i++) {
            if (edit && i === 1) continue;
            const values = { providerId: 'fixture', itemId: String(i), directUrl: 'https://fixture.invalid/live/' + i,
                name: edit && i === 2 ? 'Renamed' : 'Channel ' + i, normalizedName: 'channel ' + i, groupTitle: 'Fixture',
                categoryId: 'group', contentType: 'live', playlistOrder: i, createdAtEpochMs: 1, updatedAtEpochMs: 1 };
            staged.run('batch', ...columns.map(column => values[column] ?? null));
        }
        db.exec('COMMIT');
    }
    const builder = statements(db);
    if (compareHttp) {
        await runHttpComparison(db, staged, builder, rows);
        db.close();
        continue;
    }
    for (const step of ['initial', 'unchanged', 'partial']) {
        global.gc();
        const stageStart = performance.now();
        seed(step === 'partial');
        const stagingMs = performance.now() - stageStart;
        const start = performance.now();
        db.exec('BEGIN');
        const result = builder.apply();
        db.exec('COMMIT');
        const applyMs = performance.now() - start;
        assert.equal(db.prepare("SELECT count(*) as n FROM m3u_items WHERE providerId='fixture'").get().n, rows);
        if (step === 'partial') {
            assert.equal(db.prepare("SELECT name FROM m3u_items WHERE itemId='2'").get().name, 'Renamed');
            assert.equal(db.prepare("SELECT * FROM m3u_items WHERE itemId='1'").get(), undefined);
        }
        global.gc();
        console.log(JSON.stringify({ mode, rows, step, stagingMs, applyMs, ...result, retainedJsMiB: process.memoryUsage().heapUsed / 1048576 }));
    }
    if (mode === 'after') {
        const remove = db.prepare("DELETE FROM m3u_import_items WHERE sessionId='batch' AND itemId='2'");
        remove.run();
        db.exec('BEGIN');
        builder.apply();
        db.exec('ROLLBACK');
        assert.equal(db.prepare("SELECT name FROM m3u_items WHERE itemId='2'").get().name, 'Renamed');
        assert.equal(db.prepare('PRAGMA integrity_check').get().integrity_check, 'ok');
    }
    db.close();
}

}

async function runHttpComparison(db, staged, builder, rows) {
    const { createServer } = require('node:http');
    const { once } = require('node:events');
    const lines = Array.from({ length: rows }, (_, i) =>
        '#EXTINF:-1 tvg-id="' + i + '" group-title="Fixture",Channel ' + i +
        '\nhttps://fixture.invalid/live/' + i + '\n');
    const playlist = Buffer.from('#EXTM3U\n' + lines.join(''));
    const etag = '"fixture-v1"';
    const server = createServer((request, response) => {
        response.setHeader('ETag', etag);
        if (request.headers['if-none-match'] === etag) {
            response.writeHead(304).end();
        } else {
            response.setHeader('Content-Length', playlist.length);
            response.end(playlist);
        }
    });
    server.listen(0, '127.0.0.1');
    await once(server, 'listening');
    const url = 'http://127.0.0.1:' + server.address().port;
    const count = db.prepare("SELECT count(*) AS n FROM m3u_items WHERE providerId='fixture' AND contentType='live'");
    const freshness = db.prepare("UPDATE providers SET lastRefreshAtEpochMs=? WHERE id='fixture'");
    try {
        for (const step of ['initial', 'unchanged', 'conditional', 'unchanged', 'conditional']) {
            global.gc();
            const started = performance.now();
            const response = await fetch(url, { headers: step === 'conditional' ? { 'If-None-Match': etag } : {} });
            const payload = Buffer.from(await response.arrayBuffer());
            const received = performance.now();
            let writes = 0;
            let stagedRows = 0;
            if (step === 'conditional') {
                assert.equal(response.status, 304);
                assert.equal(payload.length, 0);
                freshness.run(Date.now());
            } else {
                assert.equal(response.status, 200);
                db.exec('DELETE FROM m3u_import_items; BEGIN;');
                const entries = payload.toString().split('\n');
                for (let line = 1; line + 1 < entries.length; line += 2) {
                    const [, itemId, name] = /^#EXTINF:-1 tvg-id="(\d+)" group-title="Fixture",(.+)$/.exec(entries[line]);
                    const values = { providerId: 'fixture', itemId, name, normalizedName: name.toLowerCase(),
                        directUrl: entries[line + 1], groupTitle: 'Fixture', categoryId: 'group',
                        contentType: 'live', playlistOrder: stagedRows, createdAtEpochMs: 1, updatedAtEpochMs: 1 };
                    staged.run('batch', ...columns.map(column => values[column] ?? null));
                    stagedRows++;
                }
                assert.equal(stagedRows, rows);
                writes = builder.apply().writes;
                freshness.run(Date.now());
                db.exec('DELETE FROM m3u_import_items; COMMIT');
            }
            assert.equal(count.get().n, rows);
            if (step !== 'initial') assert.equal(writes, 0);
            const ended = performance.now();
            console.log(JSON.stringify({ mode, rows, step, httpRequests: 1, payloadBytes: payload.length,
                networkMs: received - started, processingMs: ended - received, endToEndMs: ended - started,
                stagedRows, writes }));
        }
    } finally {
        server.close();
        await once(server, 'close');
    }
}

benchmark().catch(error => {
    console.error(error);
    process.exitCode = 1;
});

// Model process restart with durable unpublished staging, and a quota failure during the next import.
if (mode === 'after') {
    const directory = fs.mkdtempSync(path.join(require('node:os').tmpdir(), 'watchio-provider-fixture-'));
    const file = path.join(directory, 'fixture.db');
    let db;
    try {
        db = new DatabaseSync(file);
        for (const entity of schema.entities.filter(entity => ['providers','m3u_items','m3u_import_items'].includes(entity.tableName))) {
            db.exec(entity.createSql.replaceAll('${TABLE_NAME}', entity.tableName));
        }
        db.exec("INSERT INTO providers VALUES ('fixture','Synthetic','m3u_url','https://fixture.invalid',1,1,NULL,1)");
        const values = { providerId: 'fixture', itemId: 'old', directUrl: 'https://fixture.invalid/live/old',
            name: 'Last usable', normalizedName: 'last usable', groupTitle: 'Fixture', categoryId: 'group',
            contentType: 'live', playlistOrder: 0, createdAtEpochMs: 1, updatedAtEpochMs: 1 };
        const prior = columns.map(col => values[col] ?? null);
        db.prepare('INSERT INTO m3u_items VALUES (' + columns.map(() => '?').join(',') + ')').run(...prior);
        const sql = 'INSERT INTO m3u_import_items VALUES (' + ['sessionId', ...columns].map(() => '?').join(',') + ')';
        db.prepare(sql).run('interrupted', ...prior);
        db.close();
        db = new DatabaseSync(file);
        assert.equal(db.prepare('SELECT name FROM m3u_items').get().name, 'Last usable');
        assert.equal(db.prepare('SELECT sessionId FROM m3u_import_items').get().sessionId, 'interrupted');
        db.exec('DELETE FROM m3u_import_items');
        const pages = db.prepare('PRAGMA page_count').get().page_count;
        db.exec('PRAGMA max_page_count=' + pages);
        assert.throws(() => db.prepare(sql).run('quota', ...columns.map(col =>
            col === 'name' ? 'x'.repeat(2 * 1024 * 1024) : values[col] ?? null)), { errcode: 13 });
        assert.equal(db.prepare('SELECT name FROM m3u_items').get().name, 'Last usable');
        assert.equal(db.prepare('SELECT count(*) AS count FROM m3u_import_items').get().count, 0);
        assert.equal(db.prepare('PRAGMA integrity_check').get().integrity_check, 'ok');
        console.log('Restart, abandoned staging, disk-full fixture and integrity passed.');
    } finally {
        db?.close();
        if (fs.existsSync(file)) fs.unlinkSync(file);
        fs.rmdirSync(directory);
    }
}

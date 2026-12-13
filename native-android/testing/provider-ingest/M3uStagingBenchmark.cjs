const { DatabaseSync } = require('node:sqlite');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const app = path.resolve(__dirname, '../../app');
const schema = JSON.parse(fs.readFileSync(path.join(app, 'schemas/com.iamskorpz.watchioiptv.core.database.WatchioDatabase/10.json'))).database;
const source = fs.readFileSync(path.join(app, 'src/main/java/com/iamskorpz/watchioiptv/core/database/CatalogDaos.kt'), 'utf8');
const mode = process.argv[2] ?? 'before';
const columns = schema.entities.find(entity => entity.tableName === 'm3u_items').fields.map(field => field.columnName);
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

import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { DatabaseSync } from 'node:sqlite';

const schema = JSON.parse(readFileSync(new URL('../../app/schemas/com.iamskorpz.watchioiptv.core.database.WatchioDatabase/10.json', import.meta.url)));
const dao = readFileSync(new URL('../../app/src/main/java/com/iamskorpz/watchioiptv/core/database/CatalogDaos.kt', import.meta.url), 'utf8');
const sql = name => {
  const method = dao.indexOf('suspend fun ' + name + '(');
  const start = dao.lastIndexOf('@Query("""', method);
  assert.ok(start >= 0 && method > start);
  return dao.slice(start + 10, dao.indexOf('"""', start + 10));
};
const sizes = process.argv.slice(2).map(Number);
for (const rows of sizes.length ? sizes : [10000, 100000, 250000, 500000]) {
  const db = new DatabaseSync(':memory:');
  db.exec('PRAGMA foreign_keys=ON');
  const tables = schema.database.entities.filter(({ tableName }) => tableName === 'providers' || tableName.startsWith('epg_'));
  for (const entity of tables) {
    db.exec(entity.createSql.replace('${TABLE_NAME}', entity.tableName));
    for (const index of entity.indices ?? []) db.exec(index.createSql.replace('${TABLE_NAME}', entity.tableName));
  }
  db.exec("INSERT INTO providers (id, type, displayName, enabled, createdAtEpochMs, updatedAtEpochMs) VALUES ('p','xtream','Fixture',1,0,0)");
  db.exec("INSERT INTO epg_import_channels VALUES ('fixture','p','one','One','one',NULL,0)");
  const stage = db.prepare('INSERT INTO epg_import_programmes (sessionId,providerId,epgChannelId,programmeId,title,description,startTimeEpochMs,endTimeEpochMs,updatedAtEpochMs) VALUES (?,?,?,?,?,NULL,?,?,0)');
  const stagingStarted = performance.now();
  db.exec('BEGIN');
  for (let i = 0; i < rows; i++) stage.run('fixture', 'p', 'one', String(i), 'Title', i * 30, i * 30 + 30);
  db.exec('COMMIT');
  const stagingMs = performance.now() - stagingStarted;

  const page = db.prepare("SELECT * FROM epg_import_programmes WHERE sessionId='fixture' ORDER BY epgChannelId, startTimeEpochMs LIMIT 1000 OFFSET ?");
  const insert = db.prepare('INSERT INTO epg_programmes VALUES (?,?,?,?,?,?,?,?)');
  const params = { providerId: 'p', sessionId: 'fixture' };
  for (const path of ['paged', 'set-based']) {
    const changes = db.prepare("SELECT total_changes() AS n");
    const beforeWrites = changes.get().n;
    const t = performance.now();
    db.exec('BEGIN');
    if (path === 'paged') {
      db.exec("INSERT INTO epg_channels SELECT providerId,epgChannelId,displayName,normalizedName,iconUrl,updatedAtEpochMs FROM epg_import_channels");
      for (let offset = 0; offset < rows; offset += 1000) {
        for (const row of page.all(offset)) insert.run(row.providerId, row.epgChannelId, row.programmeId, row.title, row.description, row.startTimeEpochMs, row.endTimeEpochMs, row.updatedAtEpochMs);
      }
    } else {
      for (const method of ['publishStagedChannels', 'publishMissingChannels', 'publishStagedProgrammes']) db.prepare(sql(method)).run(params);
    }
    db.exec('COMMIT');
    const publishMs = performance.now() - t;
    const writes = changes.get().n - beforeWrites;
    const sqliteBytes = db.prepare("PRAGMA page_count").get().page_count * db.prepare("PRAGMA page_size").get().page_size;
    assert.equal(db.prepare('SELECT count(*) n FROM epg_programmes').get().n, rows);
    const current = db.prepare("SELECT programmeId FROM epg_programmes WHERE providerId='p' AND epgChannelId='one' AND startTimeEpochMs <= ? AND endTimeEpochMs > ? ORDER BY startTimeEpochMs DESC LIMIT 1");
    const times = [];
    for (let sample = 0; sample < 1010; sample++) {
      const id = (sample * 7919) % rows;
      const before = performance.now();
      assert.equal(current.get(id * 30 + 1, id * 30 + 1).programmeId, String(id));
      if (sample >= 10) times.push(performance.now() - before);
    }
    times.sort((a, b) => a - b);
    console.log(JSON.stringify({ rows, path, stagingMs, publishMs, writes, sqliteBytes, p50: times[499], p95: times[949], p99: times[989] }));
    if (path === 'set-based' && rows === 10000) {
      db.exec("CREATE TEMP TRIGGER stop_publication BEFORE INSERT ON epg_programmes BEGIN SELECT RAISE(ABORT,'fixture interruption'); END");
      db.exec('BEGIN; DELETE FROM epg_channels');
      db.prepare(sql('publishStagedChannels')).run(params);
      assert.throws(() => db.prepare(sql('publishStagedProgrammes')).run(params), /fixture interruption/);
      db.exec('ROLLBACK; DROP TRIGGER stop_publication');
      assert.equal(db.prepare('SELECT count(*) n FROM epg_programmes').get().n, rows);
      console.log('Publication rollback preserved the previous guide.');
    }
    db.exec('DELETE FROM epg_channels');
  }
  db.close();
}

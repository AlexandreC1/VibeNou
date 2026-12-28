import { after, before, test } from 'node:test'
import assert from 'node:assert/strict'
import { readdir } from 'node:fs/promises'
import pg from 'pg'
import { backups } from '../../src/backup.js'
import { prepareGarage } from '../../src/garage.js'
import { migrate } from '../../src/migrate.js'
import { backupSettings } from '../../src/settings.js'

const env = process.env
const place = '/prove/data'
let db
let kept
let store
const wait = (time) => new Promise((go) => setTimeout(go, time))

const add = (count) => db.query(`insert into app.members (email, password) select gen_random_uuid() || '@example.com', 'x' from generate_series(1, ${count})`)
const ship = async () => {
  const { rows: [{ name }] } = await db.query('select pg_walfile_name(pg_switch_wal()) as name')
  for (let n = 0; n < 200 && !(await readdir('/spool')).includes(name); n++) await wait(50)
  await kept.shipLogs()
}

before(async () => {
  await prepareGarage({ admin: env.GARAGE_ADMIN, token: env.GARAGE_TOKEN, name: env.BACKUP_NAME, key: env.BACKUP_ACCESS, secret: env.BACKUP_ACCESS_SECRET, room: 2e9 })
  await migrate(env.OWNER_URL)
  db = new pg.Pool({ connectionString: env.OWNER_URL, max: 1 })
  store = backupSettings().store
  for (const { name } of await store.list('')) await store.drop(name)
  kept = backups(backupSettings())
})
after(() => db.end())

test('a restore brings back the copy and everything written after it', async () => {
  await add(1000)
  await kept.full()
  await add(234)
  await ship()
  const got = await kept.prove(place)
  assert.equal(got.members, 1234)
})

test('a restore can stop at a moment before a mistake', async () => {
  const { rows: [{ at }] } = await db.query('select clock_timestamp()::text as at')
  await wait(1100)
  await db.query('delete from app.members')
  await ship()
  assert.equal((await kept.prove(place)).members, 0)
  assert.equal((await kept.prove(place, { until: at })).members, 1234)
})

test('the bucket holds nothing readable, and a changed or renamed file is refused', async () => {
  const name = (await store.list('full/')).find((one) => one.name.endsWith('/00000')).name
  const data = await store.get(name)
  assert.ok(!data.includes('example.com') && data.readUInt16BE(0) !== 0x1f8b)
  await assert.rejects(backups({ ...backupSettings(), secret: 'another key' }).prove(place))
  const spoiled = Buffer.from(data)
  spoiled[5000] ^= 1
  await store.put(name, spoiled)
  await assert.rejects(kept.prove(place))
  await store.put(name, data)
  assert.equal((await kept.prove(place)).members, 0)
})

test('old copies go, the last two always stay, and logs go only when no copy needs them', async () => {
  await add(5)
  await kept.full()
  await ship()
  await kept.full()
  await ship()
  const logs = async () => (await store.list('logs/')).length
  const before = await logs()
  assert.equal(await kept.prune(), 0)
  assert.equal((await kept.kept()).length, 3)
  await kept.prune(Date.now() + 15 * 86_400_000)
  assert.equal((await kept.kept()).length, 2)
  assert.ok(await logs() < before)
  assert.equal((await kept.prove(place)).members, 5)
})

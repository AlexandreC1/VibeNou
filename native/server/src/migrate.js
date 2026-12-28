import { readdir, readFile } from 'node:fs/promises'
import pg from 'pg'

export async function migrate(url, passwords = {}) {
  const client = new pg.Client({ connectionString: url })
  await client.connect()
  try {
    await client.query('select pg_advisory_lock(7241)')
    await client.query('create table if not exists public.steps (name text primary key, at timestamptz not null default now())')
    const done = new Set((await client.query('select name from public.steps')).rows.map((row) => row.name))
    const place = new URL('../sql/', import.meta.url)
    for (const name of (await readdir(place)).filter((one) => one.endsWith('.sql')).sort()) {
      if (done.has(name)) continue
      await client.query('begin')
      try {
        await client.query(await readFile(new URL(name, place), 'utf8'))
        await client.query('insert into public.steps (name) values ($1)', [name])
        await client.query('commit')
      } catch (error) {
        await client.query('rollback')
        throw new Error(`${name}: ${error.message}`)
      }
    }
    for (const [role, password] of Object.entries(passwords)) {
      if (password) await client.query(`alter role ${pg.escapeIdentifier(role)} password ${pg.escapeLiteral(password)}`)
    }
  } finally {
    await client.end()
  }
}


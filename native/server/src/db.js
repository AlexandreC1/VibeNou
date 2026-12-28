import pg from 'pg'

pg.types.setTypeParser(20, Number)
pg.types.setTypeParser(1184, (text) => text)
pg.types.setTypeParser(1082, (text) => text)

export function connect(url, most) {
  const pool = new pg.Pool({
    connectionString: url, max: most, idleTimeoutMillis: 30_000, connectionTimeoutMillis: 5_000,
    statement_timeout: 10_000, idle_in_transaction_session_timeout: 15_000,
  })
  pool.on('error', () => {})
  return {
    pool,
    async ask(text, values) {
      return (await pool.query(text, values)).rows
    },
    async as(member, work) {
      const client = await pool.connect()
      let broken = false
      const ask = async (text, values) => (await client.query(text, values)).rows
      try {
        const opened = client.query('begin')
        const named = client.query("select set_config('app.me', $1, true)", [member ?? ''])
        await opened
        await named
        const done = await work(ask)
        await client.query('commit')
        return done
      } catch (error) {
        try { await client.query('rollback') } catch { broken = true }
        throw error
      } finally {
        client.release(broken)
      }
    },
    close: () => pool.end(),
  }
}

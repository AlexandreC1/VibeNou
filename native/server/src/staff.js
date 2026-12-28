import pg from 'pg'

export async function staff(url, what, email, role) {
  if (!['add', 'remove', 'list'].includes(what) || (what !== 'list' && !email) || (what === 'add' && !['moderator', 'admin'].includes(role))) {
    throw new Error('Use: staff add EMAIL moderator, staff add EMAIL admin, staff remove EMAIL, or staff list')
  }
  const client = new pg.Client({ connectionString: url })
  await client.connect()
  try {
    if (what === 'list') return (await client.query('select m.email, s.role from app.staff s join app.members m on m.id = s.member_id order by m.email')).rows
    await client.query('begin')
    const { rows: [who] } = await client.query(`select m.id, m.confirmed_at is not null as confirmed, coalesce(l.is_on, false) as lock from app.members m
      left join app.locks l on l.member_id = m.id where m.email = lower($1) and m.closed_at is null and m.held_at is null for update of m`, [email])
    if (!who) throw new Error('No open account has this email. Make one in the app first.')
    if (what === 'add') {
      if (!who.confirmed) throw new Error('This account has not confirmed its email yet.')
      if (!who.lock) throw new Error('This account must turn on 2-step sign-in in the app first.')
      await client.query('insert into app.staff (member_id, role) values ($1, $2) on conflict (member_id) do update set role = excluded.role', [who.id, role])
    } else {
      await client.query('delete from app.staff where member_id = $1', [who.id])
    }
    await client.query('insert into app.audit (did, about, about_email, more) values ($1, $2, lower($3), $4)', [what === 'add' ? 'grant' : 'remove', who.id, email, role ?? ''])
    await client.query('commit')
    return []
  } finally {
    await client.end()
  }
}

if (process.argv[1]?.endsWith('/staff.js')) {
  try {
    const rows = await staff(process.env.OWNER_URL, ...process.argv.slice(2))
    console.log(rows.map((row) => `${row.email} ${row.role}`).join('\n') || 'done')
  } catch (error) {
    console.error(error.message)
    process.exitCode = 1
  }
}

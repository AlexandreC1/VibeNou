const SWEEP = 10 * 60_000

export function worker({ db, bucket, mail, warn, push, note = () => {} }) {
  let running = true
  let swept = 0
  let rest = Promise.resolve()

  const kinds = {
    async mail(data) {
      if (!mail) throw new Error('mail is not set up')
      await mail(data)
    },
    async warn(data) {
      if (warn) await warn(data)
      else note({ msg: 'nobody to warn', ...data })
    },
    async erase({ photo }) {
      if ((await db.ask('select 1 from app.profiles where photo = $1', [photo])).length) return
      await Promise.all([bucket.drop(`${photo}/card`), bucket.drop(`${photo}/small`)])
    },
    async knock({ to, chat }) {
      if (!push) return
      const [room] = await db.ask('select closed_by from app.rooms where a = least($1::uuid, $2::uuid) and b = greatest($1::uuid, $2::uuid)', [to, chat])
      if (!room || room.closed_by) return
      const devices = await db.ask('select id, token from app.devices where member_id = $1', [to])
      const results = await Promise.allSettled(devices.map(async (one) => {
        if (!await push(one.token, to, chat)) await db.ask('delete from app.devices where member_id = $1 and token = $2', [to, one.token])
      }))
      const failed = results.find((one) => one.status === 'rejected')
      if (failed) throw failed.reason
    },
  }

  async function round() {
    const jobs = await db.ask(`update app.jobs set tries = tries + 1, due_at = now() + (tries + 1) * (tries + 1) * interval '15 seconds'
      where id in (select id from app.jobs where due_at <= now() and tries < 12 order by due_at limit 20 for update skip locked) returning id, kind, data`)
    await Promise.all(jobs.map(async (job) => {
      try {
        await kinds[job.kind](job.data)
        await db.ask('delete from app.jobs where id = $1', [job.id])
      } catch (error) {
        note({ job: job.id, kind: job.kind, message: error.message })
        await db.ask('update app.jobs set failed = $2 where id = $1', [job.id, error.message.slice(0, 200)])
      }
    }))
    if (Date.now() - swept > SWEEP) {
      swept = Date.now()
      await db.ask("delete from app.counts where slot < now() - interval '2 days'")
      await db.ask('delete from app.codes where until < now()')
      await db.ask("delete from app.sessions where seen_at < now() - interval '60 days'")
      await db.ask("select app.forget('30 days')")
      await db.ask("select app.tidy('12 months')")
      await db.ask("delete from app.jobs where tries >= 12 and due_at < now() - interval '14 days'")
    }
    return jobs.length
  }

  async function loop() {
    while (running) {
      let did = 0
      try { did = await round() } catch (error) { note({ message: error.message }) }
      if (!did && running) await new Promise((go) => setTimeout(go, 1000))
    }
  }

  return { round, start() { rest = loop() }, stop() { running = false; return rest } }
}

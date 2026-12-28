import { build } from './app.js'
import { bucket } from './bucket.js'
import { connect } from './db.js'
import { mailer, warner } from './mail.js'
import { push } from './push.js'
import { review } from './review.js'
import { settings } from './settings.js'
import { worker } from './worker.js'

const kept = settings()
const photos = bucket(kept.bucket)
const say = (level, data) => console.log(JSON.stringify({ level, time: Date.now(), ...data }))
let stop

if (process.argv[2] === 'worker') {
  const db = connect(kept.desk, 3)
  const hands = worker({ db, bucket: photos, mail: mailer(kept.mail, kept.key), warn: warner(kept.mail), push: push(kept.push), note: (data) => say(50, { msg: 'job', ...data }) })
  hands.start()
  say(30, { msg: 'worker ready' })
  stop = async () => { await hands.stop(); await db.close() }
} else if (process.argv[2] === 'review') {
  const db = connect(kept.review, 3)
  const page = review({ db, key: kept.key, bucket: photos, site: kept.reviewSite, photos: kept.bucket.outside, note: (error) => say(50, { msg: 'review', code: error.code, message: error.message }) })
  await page.listen({ port: kept.port, host: kept.host })
  stop = async () => { await page.close(); await db.close() }
} else {
  const db = connect(kept.database, kept.connections)
  const app = build({ db, key: kept.key, bucket: photos, database: kept.database, logger: !kept.quiet })
  await app.listen({ port: kept.port, host: kept.host })
  stop = async () => { await app.close(); await db.close() }
}

let stopping = false
for (const signal of ['SIGTERM', 'SIGINT']) {
  process.on(signal, () => {
    if (stopping) return
    stopping = true
    setTimeout(() => process.exit(1), 15_000).unref()
    stop().then(() => process.exit(0))
  })
}

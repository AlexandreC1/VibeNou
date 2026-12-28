import { prepareGarage } from './garage.js'
import { migrate } from './migrate.js'

const env = process.env
await migrate(env.OWNER_URL, { vibenou_api: env.API_PASSWORD, vibenou_desk: env.DESK_PASSWORD, vibenou_review: env.REVIEW_PASSWORD })
if (env.GARAGE_ADMIN) {
  const what = { admin: env.GARAGE_ADMIN, token: env.GARAGE_TOKEN, name: env.BUCKET_NAME, key: env.BUCKET_KEY, secret: env.BUCKET_SECRET, room: Number(env.GARAGE_ROOM) }
  for (let tries = 20; ; tries--) {
    try {
      await prepareGarage(what)
      break
    } catch (error) {
      if (!tries) throw error
      await new Promise((go) => setTimeout(go, 1000))
    }
  }
}
console.log('ready')

import { initializeApp } from 'firebase-admin/app'
import { getAuth } from 'firebase-admin/auth'
import { FieldValue, getFirestore } from 'firebase-admin/firestore'
import { onDocumentCreated } from 'firebase-functions/v2/firestore'
import { HttpsError, onCall } from 'firebase-functions/v2/https'
import * as members from './account.js'
import { choose, dayOf, POOL } from './choose.js'
import * as bell from './knock.js'

initializeApp()

export const step = onCall({ maxInstances: 5 }, members.step)
export const leave = onCall({ maxInstances: 5, timeoutSeconds: 300 }, members.leave)
export const knock = onDocumentCreated({ document: 'chatRooms/{room}/messages/{message}', maxInstances: 5 }, bell.knock)

export const today = onCall({ maxInstances: 5 }, async (request) => {
  const uid = members.signedIn(request)
  if (request.auth.token.email_verified !== true) throw new HttpsError('failed-precondition', 'confirm')
  const db = getFirestore()
  const home = db.doc(`users/${uid}`)
  const day = dayOf(new Date())
  const page = home.collection('days').doc(day)

  const kept = await page.get()
  if (kept.exists && kept.get('people').length > 0) return { day, people: kept.get('people') }

  const [account, card, met, blocks] = await Promise.all([
    home.get(), db.doc(`profiles/${uid}`).get(),
    home.collection('met').select().get(), home.collection('blockedUsers').select().get(),
  ])
  if (!card.exists || !account.get('gender')) throw new HttpsError('failed-precondition', 'profile')

  const me = describe(uid, account, card)
  const looking = me.preferredGender == null ? ['female', 'male'] : [me.preferredGender]
  const pools = await Promise.all(looking.flatMap((gender) => [me.gender, null].map((preferred) =>
    db.collection('users').where('gender', '==', gender).where('preferredGender', '==', preferred)
      .orderBy('lastActive', 'desc').limit(POOL).select('gender', 'preferredGender').get())))
  const known = new Set(met.docs.map((one) => one.id))
  const blocked = new Set(blocks.docs.map((one) => one.id))
  const fresh = pools.flatMap((pool) => pool.docs)
    .filter((one) => one.id !== uid && !known.has(one.id) && !blocked.has(one.id)).slice(0, POOL)
  if (fresh.length === 0) return { day, people: [] }

  const [cards, against, people] = await Promise.all([
    db.getAll(...fresh.map((one) => db.doc(`profiles/${one.id}`))),
    db.getAll(...fresh.map((one) => db.doc(`users/${one.id}/blockedUsers/${uid}`))),
    getAuth().getUsers(fresh.map((one) => ({ uid: one.id }))),
  ])
  const confirmed = new Set(people.users.filter((one) => one.emailVerified && !one.disabled).map((one) => one.uid))
  against.forEach((one, at) => one.exists && blocked.add(fresh[at].id))
  const candidates = fresh.flatMap((one, at) =>
    cards[at].exists ? [{ ...describe(one.id, one, cards[at]), verified: confirmed.has(one.id) }] : [])
  const chosen = choose(me, candidates, { met: known, blocked })
  if (chosen.length === 0) return { day, people: [] }

  const batch = db.batch()
  batch.set(page, { people: chosen, at: FieldValue.serverTimestamp() })
  chosen.forEach((id) => batch.set(home.collection('met').doc(id), { at: FieldValue.serverTimestamp(), day }))
  await batch.commit()
  return { day, people: chosen }
})

function describe(id, account, card) {
  return {
    id,
    gender: account.get('gender'),
    preferredGender: account.get('preferredGender') ?? null,
    age: card.get('age'),
    from: card.get('from'),
    livesIn: card.get('livesIn'),
    interests: card.get('interests') ?? [],
    words: (card.get('moments') ?? []).length,
  }
}

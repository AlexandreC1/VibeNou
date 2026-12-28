import { getAuth } from 'firebase-admin/auth'
import { FieldPath, FieldValue, Filter, getFirestore } from 'firebase-admin/firestore'
import { HttpsError } from 'firebase-functions/v2/https'
import { answer, match, newCodes, newSecret, SESSIONS } from './step.js'

const FRESH = 5 * 60

export function signedIn(request) {
  const { auth } = request
  if (!auth) throw new HttpsError('unauthenticated', 'sign-in')
  if (auth.token.step && !(auth.token.ok ?? []).includes(auth.token.auth_time)) {
    throw new HttpsError('permission-denied', 'step')
  }
  return auth.uid
}

function justNow(request) {
  if (Date.now() / 1000 - request.auth.token.auth_time > FRESH) throw new HttpsError('failed-precondition', 'fresh')
}

async function setClaims(uid, edit) {
  const { customClaims } = await getAuth().getUser(uid)
  await getAuth().setCustomUserClaims(uid, edit({ ...customClaims }))
}

const letIn = (uid, time) => setClaims(uid, (claims) =>
  ({ ...claims, step: true, ok: [...(claims.ok ?? []).filter((one) => one !== time), time].slice(-SESSIONS) }))

async function check(uid, code) {
  const db = getFirestore()
  const place = db.doc(`locks/${uid}`)
  return db.runTransaction(async (turn) => {
    const lock = await turn.get(place)
    if (!lock.get('on')) throw new HttpsError('failed-precondition', 'off')
    const { reply, change } = answer(uid, lock.data(), code, Date.now())
    if (change) turn.update(place, change)
    return reply
  })
}

export async function step(request) {
  if (!request.auth) throw new HttpsError('unauthenticated', 'sign-in')
  const { uid, token } = request.auth
  const place = getFirestore().doc(`locks/${uid}`)
  const code = request.data?.code

  switch (request.data?.do) {
    case 'start': {
      signedIn(request)
      justNow(request)
      if ((await place.get()).get('on')) throw new HttpsError('failed-precondition', 'on')
      const secret = newSecret()
      await place.set({ on: false, secret, at: FieldValue.serverTimestamp() })
      const name = encodeURIComponent(`VibeNou:${token.email ?? ''}`)
      return { secret, link: `otpauth://totp/${name}?secret=${secret}&issuer=VibeNou` }
    }
    case 'confirm': {
      signedIn(request)
      const lock = await place.get()
      if (!lock.exists || lock.get('on')) throw new HttpsError('failed-precondition', 'start')
      const used = match(lock.get('secret'), code, Date.now())
      if (used == null) return {}
      const { codes, kept } = newCodes(uid)
      await place.update({ on: true, used, codes: kept, wrong: 0, until: 0, turns: 0 })
      await letIn(uid, token.auth_time)
      return { done: true, codes }
    }
    case 'pass': {
      const reply = await check(uid, code)
      if (reply.done) await letIn(uid, token.auth_time)
      return reply
    }
    case 'stop': {
      signedIn(request)
      const reply = await check(uid, code)
      if (reply.done) {
        await setClaims(uid, ({ step, ok, ...rest }) => rest)
        await place.delete()
      }
      return reply
    }
    default:
      throw new HttpsError('invalid-argument', 'do')
  }
}

export async function leave(request) {
  const uid = signedIn(request)
  justNow(request)
  const db = getFirestore()
  const mine = (name, ...fields) =>
    db.collection(name).where(Filter.or(...fields.map((field) => Filter.where(field, '==', uid)))).get()

  const card = await db.doc(`profiles/${uid}`).get()
  const reports = await db.collection('reports').where('reportedUserId', '==', uid).get()
  await many(db, reports.docs, (batch, one) => batch.update(one.ref, {
    reportedName: card.get('name') ?? one.get('reportedName') ?? '', reportedEmail: request.auth.token.email ?? '',
    reportedLeftAt: FieldValue.serverTimestamp(),
  }))

  await db.recursiveDelete(db.doc(`profiles/${uid}`))
  const rooms = await db.collection('chatRooms').where('participants', 'array-contains', uid).select().get()
  for (const room of rooms.docs) await db.recursiveDelete(room.ref)

  const traces = await Promise.all([
    db.collectionGroup('blockedUsers').where('who', '==', uid).get(),
    mine('profileViews', 'viewerId', 'viewedUserId'), mine('matches', 'userId1', 'userId2'),
    mine('successStories', 'userId'), mine('security_events', 'userId'), mine('notifications_queue', 'userId', 'senderId'),
    db.collection('rateLimits').where(FieldPath.documentId(), '>=', `${uid}_`)
      .where(FieldPath.documentId(), '<', `${uid}_\uf8ff`).get(),
  ])
  await many(db, traces.flatMap((found) => found.docs), (batch, one) => batch.delete(one.ref))
  for (const path of ['users', 'auditLogs', 'dailyRewards', 'locks']) await db.recursiveDelete(db.doc(`${path}/${uid}`))

  await getAuth().deleteUser(uid)
  return { done: true }
}

async function many(db, docs, edit) {
  for (let at = 0; at < docs.length; at += 400) {
    const batch = db.batch()
    docs.slice(at, at + 400).forEach((one) => edit(batch, one))
    await batch.commit()
  }
}

import { after, before, beforeEach, test } from 'node:test'
import { readFileSync } from 'node:fs'
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing'
import {
  addDoc, Bytes, collection, deleteDoc, deleteField, doc, getDoc, getDocs, limit, query, serverTimestamp, setDoc, Timestamp,
  updateDoc, where, writeBatch,
} from 'firebase/firestore'

const [host, port] = (process.env.FIRESTORE_EMULATOR_HOST ?? '127.0.0.1:8080').split(':')
const file = process.env.RULES ?? new URL('../firestore.rules', import.meta.url)
let env
let nadege
let ralph
let unverified
let stranger

const account = (name) => ({
  uid: name,
  name,
  email: `${name}@example.com`,
  age: 30,
  bio: '',
  interests: [],
  createdAt: Timestamp.fromMillis(0),
  twoFactorSecret: 'secret',
})

const card = (photoHidden = true) => ({ name: 'Nadège', age: 29, from: 'Jakmèl', photoHidden, updatedAt: serverTimestamp() })

const picture = (size = 1000) => ({
  image: Bytes.fromUint8Array(new Uint8Array(size)), small: Bytes.fromUint8Array(new Uint8Array(100)), updatedAt: serverTimestamp(),
})

const message = (from, to, more = {}) => ({
  senderId: from, receiverId: to, message: 'Bonjou', timestamp: serverTimestamp(), isRead: false, ...more,
})

const ROOM = 'chatRooms/nadege_ralph'

const send = (db, from, to, { room = {}, open = false, id = 'm1', text = {} } = {}) => {
  const batch = writeBatch(db)
  const last = { lastMessage: 'Bonjou', lastMessageTime: serverTimestamp(), lastSender: from }
  if (open) {
    batch.set(doc(db, ROOM), { participants: ['nadege', 'ralph'], first: from, answered: false, unreadCount: { [to]: 1 }, ...last, ...room })
  } else {
    batch.update(doc(db, ROOM), { ...last, ...room })
  }
  batch.set(doc(db, ROOM, 'messages', id), message(from, to, text))
  return batch.commit()
}

const block = (db, me, other) => {
  const batch = writeBatch(db)
  batch.set(doc(db, 'users', me, 'blockedUsers', other), { blockedAt: serverTimestamp(), reason: 'other' })
  batch.update(doc(db, ROOM), { closedBy: me })
  return batch.commit()
}

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-vibenou',
    firestore: { host, port: Number(port), rules: readFileSync(file, 'utf8') },
  })
  nadege = env.authenticatedContext('nadege', { email_verified: true }).firestore()
  ralph = env.authenticatedContext('ralph', { email_verified: true }).firestore()
  stranger = env.authenticatedContext('stranger', { email_verified: true }).firestore()
  unverified = env.authenticatedContext('stanley', { email_verified: false }).firestore()
})

beforeEach(async () => {
  await env.clearFirestore()
  await env.withSecurityRulesDisabled(async (admin) => {
    const db = admin.firestore()
    for (const name of ['nadege', 'ralph', 'stanley']) await setDoc(doc(db, 'users', name), account(name))
    await setDoc(doc(db, 'users/ralph/met/nadege'), { day: '2026-12-28' })
    await setDoc(doc(db, 'profiles/nadege'), { name: 'Nadège', age: 29, photoHidden: true })
  })
})

after(() => env.cleanup())

test('a member reads their own account', () => assertSucceeds(getDoc(doc(nadege, 'users/nadege'))))

test('nobody else reads an account', async () => {
  await assertFails(getDoc(doc(ralph, 'users/nadege')))
  await assertFails(getDocs(query(collection(ralph, 'users'), limit(5))))
})

test('a profile carries only what members should see', async () => {
  await assertSucceeds(setDoc(doc(nadege, 'profiles/nadege'), card()))
  await assertSucceeds(getDoc(doc(ralph, 'profiles/nadege')))
  await assertFails(setDoc(doc(nadege, 'profiles/nadege'), { ...card(), email: 'nadege@example.com' }))
  await assertFails(setDoc(doc(nadege, 'profiles/nadege'), { ...card(), age: 17 }))
  await assertFails(setDoc(doc(ralph, 'profiles/nadege'), card()))
})

test('profiles open only for people who were introduced', async () => {
  await setDoc(doc(nadege, 'profiles/nadege'), card())
  await setDoc(doc(ralph, 'profiles/ralph'), card())
  await assertSucceeds(getDoc(doc(ralph, 'profiles/nadege')))
  await assertFails(getDoc(doc(nadege, 'profiles/ralph')))
  await assertFails(getDoc(doc(unverified, 'profiles/nadege')))
  await assertFails(getDocs(query(collection(ralph, 'profiles'), limit(5))))
  await assertFails(setDoc(doc(nadege, 'users/nadege/met/ralph'), { day: '2026-12-28' }))
  await assertSucceeds(send(ralph, 'ralph', 'nadege', { open: true }))
  await assertSucceeds(getDoc(doc(nadege, 'profiles/ralph')))
})

test('a hidden photo opens for one chosen person at a time', async () => {
  await setDoc(doc(nadege, 'profiles/nadege'), card(true))
  await assertSucceeds(setDoc(doc(nadege, 'profiles/nadege/photo/current'), picture()))
  await assertFails(getDoc(doc(ralph, 'profiles/nadege/photo/current')))
  await assertFails(setDoc(doc(ralph, 'profiles/nadege/shownTo/ralph'), { shownAt: serverTimestamp() }))
  await assertSucceeds(setDoc(doc(nadege, 'profiles/nadege/shownTo/ralph'), { shownAt: serverTimestamp() }))
  await assertSucceeds(getDoc(doc(ralph, 'profiles/nadege/photo/current')))
  await assertSucceeds(deleteDoc(doc(nadege, 'profiles/nadege/shownTo/ralph')))
  await assertFails(getDoc(doc(ralph, 'profiles/nadege/photo/current')))
})

test('a shown photo is open to members', async () => {
  await setDoc(doc(nadege, 'profiles/nadege'), card(false))
  await setDoc(doc(nadege, 'profiles/nadege/photo/current'), picture())
  await assertSucceeds(getDoc(doc(ralph, 'profiles/nadege/photo/current')))
  await assertFails(getDoc(doc(unverified, 'profiles/nadege/photo/current')))
})

test('one message until the other person answers', async () => {
  await assertFails(send(nadege, 'nadege', 'ralph', { open: true }))
  await assertSucceeds(send(ralph, 'ralph', 'nadege', { open: true }))
  await assertFails(send(ralph, 'ralph', 'nadege', { id: 'm2' }))
  await assertFails(send(ralph, 'ralph', 'nadege', { id: 'm2', room: { answered: true } }))
  await assertFails(send(nadege, 'nadege', 'ralph', { id: 'm3' }))
  await assertSucceeds(send(nadege, 'nadege', 'ralph', { id: 'm3', room: { answered: true } }))
  await assertSucceeds(send(ralph, 'ralph', 'nadege', { id: 'm4' }))
})

test('nobody writes as someone else, changes or deletes a message, or reads a stranger\'s chat', async () => {
  await send(ralph, 'ralph', 'nadege', { open: true })
  await assertFails(send(nadege, 'ralph', 'nadege', { id: 'm2' }))
  await assertFails(send(nadege, 'nadege', 'ralph', { id: 'm2', room: { answered: true }, text: { timestamp: Timestamp.fromMillis(0) } }))
  await assertFails(updateDoc(doc(ralph, ROOM, 'messages/m1'), { message: 'Lòt bagay' }))
  await assertFails(deleteDoc(doc(ralph, ROOM, 'messages/m1')))
  await assertFails(getDoc(doc(stranger, ROOM)))
  await assertFails(getDocs(collection(stranger, ROOM, 'messages')))
  await assertFails(getDocs(query(collection(stranger, 'chatRooms'), where('participants', 'array-contains', 'nadege'))))
  await assertSucceeds(getDocs(query(collection(nadege, 'chatRooms'), where('participants', 'array-contains', 'nadege'))))
})

for (const [who, against] of [['nadege', 'ralph'], ['ralph', 'nadege']]) {
  test(`a block by ${who} closes the old chat, profiles and photos`, async () => {
    const db = { nadege, ralph }
    await setDoc(doc(nadege, 'profiles/nadege'), card(false))
    await setDoc(doc(ralph, 'profiles/ralph'), card(false))
    await setDoc(doc(db[who], `profiles/${who}/photo/current`), picture())
    await send(ralph, 'ralph', 'nadege', { open: true })
    await send(nadege, 'nadege', 'ralph', { id: 'm2', room: { answered: true } })
    await assertFails(updateDoc(doc(db[who], ROOM), { closedBy: who }))
    await assertSucceeds(block(db[who], who, against))
    await assertFails(send(db[against], against, who, { id: 'm3' }))
    await assertFails(send(db[who], who, against, { id: 'm3' }))
    await assertFails(getDocs(collection(db[against], ROOM, 'messages')))
    await assertSucceeds(getDocs(collection(db[who], ROOM, 'messages')))
    await assertFails(getDoc(doc(db[against], `profiles/${who}`)))
    await assertFails(getDoc(doc(db[against], `profiles/${who}/photo/current`)))
    await assertFails(getDoc(doc(db[against], `users/${who}/blockedUsers/${against}`)))
    await assertFails(updateDoc(doc(db[against], ROOM), { closedBy: deleteField() }))
    await assertSucceeds(deleteDoc(doc(db[who], `users/${who}/blockedUsers/${against}`)))
    await assertSucceeds(updateDoc(doc(db[who], ROOM), { closedBy: deleteField() }))
    await assertSucceeds(send(db[against], against, who, { id: 'm4' }))
  })
}

test('a report carries its chat, only for people in that chat', async () => {
  const report = (from, about, more = {}) => ({
    reporterId: from, reportedUserId: about, category: 'harassment', reason: 'Li joure m', timestamp: serverTimestamp(),
    status: 'pending', reviewed: false, ...more,
  })
  const chat = { chatRoomId: 'nadege_ralph', messages: [{ id: 'm1', senderId: 'ralph', message: 'Bonjou' }] }
  await assertFails(addDoc(collection(nadege, 'reports'), report('nadege', 'ralph', chat)))
  await send(ralph, 'ralph', 'nadege', { open: true })
  await assertSucceeds(addDoc(collection(nadege, 'reports'), report('nadege', 'ralph', chat)))
  await assertSucceeds(addDoc(collection(nadege, 'reports'), report('nadege', 'ralph')))
  await assertFails(addDoc(collection(stranger, 'reports'), report('stranger', 'ralph', chat)))
  await assertFails(addDoc(collection(ralph, 'reports'), report('nadege', 'ralph')))
  await assertFails(getDocs(query(collection(ralph, 'reports'), where('reportedUserId', '==', 'ralph'))))
})

test('a member cannot mark their own email as verified', async () => {
  await assertFails(updateDoc(doc(unverified, 'users/stanley'), { emailVerified: true }))
  await assertSucceeds(updateDoc(doc(unverified, 'users/stanley'), { bio: 'Bonjou' }))
})

test('an oversized photo is refused', () =>
  assertFails(setDoc(doc(nadege, 'profiles/nadege/photo/current'), picture(300001))))

test('with 2-step on, a password alone opens nothing', async () => {
  const open = (ok, time) => env.authenticatedContext('ralph', { email_verified: true, step: true, ok, auth_time: time }).firestore()
  const halfway = open([100], 200)
  await assertFails(getDoc(doc(halfway, 'users/ralph')))
  await assertFails(getDoc(doc(halfway, 'profiles/nadege')))
  await assertFails(send(halfway, 'ralph', 'nadege', { open: true }))
  await assertFails(getDoc(doc(env.authenticatedContext('ralph', { step: true, auth_time: 200 }).firestore(), 'users/ralph')))
  await assertSucceeds(getDoc(doc(open([100, 200], 200), 'users/ralph')))
})

test('nobody reads the 2-step secret, not even its owner', async () => {
  await env.withSecurityRulesDisabled((admin) => setDoc(doc(admin.firestore(), 'locks/nadege'), { secret: 'x', on: true }))
  await assertFails(getDoc(doc(nadege, 'locks/nadege')))
  await assertFails(getDoc(doc(ralph, 'locks/nadege')))
  await assertFails(deleteDoc(doc(nadege, 'locks/nadege')))
  await assertFails(setDoc(doc(nadege, 'locks/nadege'), { on: false }))
})

test('a phone is registered only by its owner', async () => {
  const device = { token: 'abc', system: 'android', at: serverTimestamp() }
  await assertSucceeds(setDoc(doc(nadege, 'users/nadege/devices/one'), device))
  await assertFails(setDoc(doc(ralph, 'users/nadege/devices/two'), device))
  await assertFails(getDoc(doc(ralph, 'users/nadege/devices/one')))
  await assertFails(getDocs(collection(ralph, 'knocks')))
  await assertSucceeds(deleteDoc(doc(nadege, 'users/nadege/devices/one')))
})

test('nobody writes to a person who has left', async () => {
  await env.withSecurityRulesDisabled((admin) => deleteDoc(doc(admin.firestore(), 'profiles/nadege')))
  await assertFails(send(ralph, 'ralph', 'nadege', { open: true }))
})

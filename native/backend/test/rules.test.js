import { after, before, beforeEach, test } from 'node:test'
import { readFileSync } from 'node:fs'
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing'
import {
  addDoc, Bytes, collection, deleteDoc, doc, getDoc, getDocs, limit, query, serverTimestamp, setDoc, Timestamp, updateDoc,
} from 'firebase/firestore'

const [host, port] = (process.env.FIRESTORE_EMULATOR_HOST ?? '127.0.0.1:8080').split(':')
const file = process.env.RULES ?? new URL('../firestore.rules', import.meta.url)
let env
let nadege
let ralph
let unverified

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

const message = (from, to) => ({
  senderId: from, receiverId: to, message: 'Bonjou', timestamp: Timestamp.now(), isRead: false,
})

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-vibenou',
    firestore: { host, port: Number(port), rules: readFileSync(file, 'utf8') },
  })
  nadege = env.authenticatedContext('nadege', { email_verified: true }).firestore()
  ralph = env.authenticatedContext('ralph', { email_verified: true }).firestore()
  unverified = env.authenticatedContext('stanley', { email_verified: false }).firestore()
})

beforeEach(async () => {
  await env.clearFirestore()
  await env.withSecurityRulesDisabled(async (admin) => {
    const db = admin.firestore()
    for (const name of ['nadege', 'ralph', 'stanley']) await setDoc(doc(db, 'users', name), account(name))
    await setDoc(doc(db, 'chatRooms', 'nadege_ralph'), { participants: ['nadege', 'ralph'], unreadCount: {} })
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

test('profiles are read a few at a time by verified members', async () => {
  await assertSucceeds(getDocs(query(collection(ralph, 'profiles'), limit(30))))
  await assertFails(getDocs(collection(ralph, 'profiles')))
  await assertFails(getDocs(query(collection(unverified, 'profiles'), limit(5))))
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

test('a block stops messages and profiles in both directions', async () => {
  const room = (db) => collection(db, 'chatRooms/nadege_ralph/messages')
  await setDoc(doc(nadege, 'profiles/nadege'), card())
  await assertSucceeds(addDoc(room(ralph), message('ralph', 'nadege')))
  await setDoc(doc(nadege, 'users/nadege/blockedUsers/ralph'), { blockedAt: Timestamp.now(), reason: 'other' })
  await assertFails(addDoc(room(ralph), message('ralph', 'nadege')))
  await assertFails(addDoc(room(nadege), message('nadege', 'ralph')))
  await assertFails(getDoc(doc(ralph, 'profiles/nadege')))
})

test('a member cannot mark their own email as verified', async () => {
  await assertFails(updateDoc(doc(unverified, 'users/stanley'), { emailVerified: true }))
  await assertSucceeds(updateDoc(doc(unverified, 'users/stanley'), { bio: 'Bonjou' }))
})

test('an oversized photo is refused', () =>
  assertFails(setDoc(doc(nadege, 'profiles/nadege/photo/current'), picture(300001))))

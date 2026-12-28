import { getFirestore } from 'firebase-admin/firestore'
import { getMessaging } from 'firebase-admin/messaging'
import { envelope } from './letter.js'

const GONE = ['messaging/registration-token-not-registered', 'messaging/invalid-registration-token']

export async function knock(event) {
  const said = event.data?.data()
  if (!said) return
  const db = getFirestore()
  const room = await db.doc(`chatRooms/${event.params.room}`).get()
  if (!room.exists || room.get('closedBy')) return
  const devices = await db.collection(`users/${said.receiverId}/devices`).get()
  await Promise.all(devices.docs.map(async (device) => {
    const letter = envelope(device.get('token'), said.receiverId, said.senderId)
    if (process.env.FUNCTIONS_EMULATOR) return db.collection('knocks').add({ to: said.receiverId, ...letter })
    try {
      await getMessaging().send(letter)
    } catch (error) {
      if (!GONE.includes(error.code)) throw error
      await device.ref.delete()
    }
  }))
}

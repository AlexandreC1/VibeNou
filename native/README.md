# VibeNou native

- `core`: shared Kotlin (sign-in, daily people, notes, text in Kreyòl, French and English). Builds for Android and iOS.
- `android`: the Android app, Jetpack Compose.

Build a test app:

    ./gradlew :android:assemblePreview

Run the shared tests:

    ./gradlew :core:jvmTest

The preview installs beside the current app as `com.vibenou.vibenou.preview`. The key in `android/preview.keystore` signs previews only and must never sign a store release.

In the preview, sign-in uses the existing Firebase project, while new accounts and profiles stay on the phone. The people shown are samples from `SampleTodayRepository`; notes stay on the phone.

The `lab` build runs the whole joining flow against local Firebase emulators, from the Android emulator:

    cd backend && npm ci --prefix functions && npx firebase-tools@14 emulators:start --only auth,firestore,functions --project demo-vibenou
    ./gradlew :android:assembleLab
    python3 scripts/walk.py lab android/build/outputs/apk/lab/android-lab.apk shots


## Account, 2-step sign-in and alerts

- `leave` deletes a member: profile, photo, chats, devices, 2-step secret and sign-in. Reports stay; a report about the member keeps their name and email.
- `step` turns 2-step sign-in on and off. The secret lives in `locks`, which no member can read, and a session without the code is refused by the rules and by every function.
- `knock` tells the other person's phone that a message is waiting. It sends two ids, never a name or words. In the emulators it writes to `knocks` instead of sending, and the walk hands the alert to the phone.

## Photos

All from Unsplash under the Unsplash License.

- Hillside: Heather Suggitt, unsplash.com/photos/P8ZZ0aofrXI
- Window and headwrap: Chayene Rafaela, unsplash.com/photos/_U_Padn-Z0A
- Braids and cap: Gylain Omer, unsplash.com/photos/-oy4ga6mneo
- Light jacket: Jonathan Majam, unsplash.com/photos/bYz9DjNZbwQ
- Moto in Saint-Marc: Claudia Altamimi, unsplash.com/photos/Nx08zG4L0H8
- Port-Salut: Claudia Altamimi, unsplash.com/photos/y0u6nf6BA1s

Fonts: Rosario and Playwrite FR Moderne, SIL Open Font License 1.1, cut down to Latin letters. The licences are in `android/licenses`.

## Access rules

`backend/functions` picks up to five people a day for each confirmed member, both ways round, and records who was introduced to whom. Profiles, photos and chats open only between people who were introduced. It is not deployed.

`backend/firestore.rules` is the proposed replacement for the rules in the repository root. It is not deployed. Accounts become private to their owner, and members read a separate `profiles` record that holds no email, location or sign-in data.

    cd backend && npm ci && npm test && npm test --prefix functions

The tests need the Firestore emulator on port 8080.

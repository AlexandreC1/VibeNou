# VibeNou native

- `core`: shared Kotlin (sign-in, daily people, notes, text in Kreyòl, French and English). Builds for Android and iOS.
- `android`: the Android app, Jetpack Compose.

Build a test app:

    ./gradlew :android:assemblePreview

Run the shared tests:

    ./gradlew :core:jvmTest

The preview installs beside the current app as `com.vibenou.vibenou.preview`. The key in `android/preview.keystore` signs previews only and must never sign a store release.

Sign-in uses the existing Firebase project. The people shown are samples from `SampleTodayRepository`; notes stay on the phone.

## Photos

All from Unsplash under the Unsplash License.

- Hillside: Heather Suggitt, unsplash.com/photos/P8ZZ0aofrXI
- Window and headwrap: Chayene Rafaela, unsplash.com/photos/_U_Padn-Z0A
- Braids and cap: Gylain Omer, unsplash.com/photos/-oy4ga6mneo
- Light jacket: Jonathan Majam, unsplash.com/photos/bYz9DjNZbwQ
- Moto in Saint-Marc: Claudia Altamimi, unsplash.com/photos/Nx08zG4L0H8
- Port-Salut: Claudia Altamimi, unsplash.com/photos/y0u6nf6BA1s

Font: Albert Sans, SIL Open Font License 1.1.

## Access rules

`backend/firestore.rules` is the proposed replacement for the rules in the repository root. It is not deployed. Accounts become private to their owner, and members read a separate `profiles` record that holds no email, location or sign-in data.

    cd backend && npm ci && npm test

The tests need the Firestore emulator on port 8080.

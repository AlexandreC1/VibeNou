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
- Braids and cap: Gylain Omer, unsplash.com/photos/-oy4ga6mneo
- Moto in Saint-Marc: Claudia Altamimi, unsplash.com/photos/Nx08zG4L0H8
- Port-Salut: Claudia Altamimi, unsplash.com/photos/y0u6nf6BA1s
- Light jacket: Jonathan Majam, unsplash.com/photos/bYz9DjNZbwQ
- Bass: David Kimmel Ossa, unsplash.com/photos/1Z3WgkIpUVA
- Bow: Malama Mushitu, unsplash.com/photos/tL7YcFZTe_M

Fonts: DM Serif Display and Atkinson Hyperlegible Next, SIL Open Font License 1.1.

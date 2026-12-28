# VibeNou native

- `core`: shared Kotlin (sign-in, daily people, notes, text in Kreyòl, French and English). Builds for Android and iOS.
- `android`: the Android app, Jetpack Compose.

Build a test app:

    ./gradlew :android:assemblePreview

Run the shared tests:

    ./gradlew :core:jvmTest

The preview installs beside the current app as `com.vibenou.vibenou.preview`. The key in `android/preview.keystore` signs previews only and must never sign a store release.

In the preview everything stays on the phone: accounts, profiles and notes. The people shown are samples from `SampleDirectory`. It never talks to a server.

The `lab` build runs the whole app against a server on the same computer, from the Android emulator:

    cd server && npm ci && test/lab/start && cd ..
    ./gradlew :android:assembleLab
    python3 scripts/walk.py lab android/build/outputs/apk/lab/android-lab.apk shots

## Server

`server/start` builds and starts everything with Docker Compose: PostgreSQL, a photo bucket, the API, a worker, the backup guard and Caddy. The first run writes `.env` with new random secrets; keep a copy of `SECRET_KEY` and `BACKUP_KEY` somewhere else, because sealed secrets and backups cannot be opened without them.

- `API_SITE` and `PHOTO_SITE` are the two addresses, such as `https://api.example.com` and `https://photos.example.com`.
- `REVIEW_SITE` is the address of the page where reports are read, such as `https://reports.example.com`.
- `API_COPIES` runs more copies of the API. They share nothing but the database.
- To use another bucket, set `BUCKET_URL`, `BUCKET_REGION`, `BUCKET_KEY` and `BUCKET_SECRET`, empty `COMPOSE_PROFILES`, `GARAGE_ADMIN` and `BUCKET_PUBLIC_URL`, and copy the files across.
- `ARCHIVE=on` with the `BACKUP_` settings copies the database off the server every night and every change within five minutes. A restore is tried every week.

Reports are read on their own page, by the people given access from the server:

    ./start staff add name@example.com admin
    ./start staff remove name@example.com

The account must exist in the app, with its email confirmed and 2-step sign-in on. The page reaches the database only through functions that write to the log before they answer. Closing a report, suspending an account and lifting a suspension are all logged for 12 months.

Tests: `npm test` needs a PostgreSQL and a Garage; `test/backup/run` brings a backup back. The workflow shows both.

Deleting an account removes the profile, photo, sign-in and phones at once and closes its chats. The closed chats are erased after 30 days, so a person can still be reported after leaving. Reports stay.

## Photos

All from Unsplash under the Unsplash License.

- Hillside: Heather Suggitt, unsplash.com/photos/P8ZZ0aofrXI
- Window and headwrap: Chayene Rafaela, unsplash.com/photos/_U_Padn-Z0A
- Braids and cap: Gylain Omer, unsplash.com/photos/-oy4ga6mneo
- Light jacket: Jonathan Majam, unsplash.com/photos/bYz9DjNZbwQ
- Moto in Saint-Marc: Claudia Altamimi, unsplash.com/photos/Nx08zG4L0H8
- Port-Salut: Claudia Altamimi, unsplash.com/photos/y0u6nf6BA1s

Fonts: Rosario and Playwrite FR Moderne, SIL Open Font License 1.1, cut down to Latin letters. The licences are in `android/licenses`.

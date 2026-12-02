# Android Bug Tracker

Minimal university assignment: Kotlin, Compose, Room, repository, Retrofit,
ViewModel and WorkManager. Two screens: issue list and create/edit form.
No accounts or cloud services.

## Run
Requires JDK 17 or 21, Android SDK 35, Python 3.9+, and an Android emulator.
In Android Studio select JDK 17 or 21 as the Gradle JDK (Java 25 is incompatible
with this Gradle version).
Open this directory in Android Studio and sync Gradle. Run the app configuration.
Alternatively set JAVA_HOME and ANDROID_HOME, then run:
`./gradlew assembleDebug` (Windows: `gradlew.bat assembleDebug`).
Install app/build/outputs/apk/debug/app-debug.apk on the emulator.

In another terminal run `python server/server.py` from the repository root.
The server uses only Python's standard library and creates server/issues.db.
It listens on port 8000; the debug app uses http://10.0.2.2:8000/.
Release builds disallow cleartext HTTP and require an HTTPS endpoint for remote use.
The local server has no authentication: use only on a trusted development network.

## Behavior
Create, edit and delete work locally. Titles are required and limited to 120
characters; descriptions are limited to 4000. The v1.1 hotfix adds these bounds
on the client and server to prevent oversized submissions. Save schedules network-constrained work;
Sync queues the same work manually. Pending work retries connection errors,
HTTP 408/429 and server errors with exponential backoff starting at 30 seconds.
Errors 409 and 422 are persistent errors and are excluded from automatic retry.
Editing and saving an error record creates a new attempt; a version conflict
requires deliberate reconciliation with server data outside this minimal app.

Room is the source of truth. Deleted records remain as tombstones locally and
remotely. Downloads never overwrite pending or error records. The server checks
integer versions atomically and remembers mutation UUIDs to make uploads
idempotent after lost responses. Upload acknowledgements preserve concurrent edits.
All changes in a request are sent by PUT /issues/{UUID}; a deleted=true request
performs logical deletion. GET /issues includes tombstones for synchronization.

The ViewModel exposes Room state and stores the one active draft in private
SharedPreferences using serialized background writes. Back retains it; Discard
clears it. Only one draft is supported. Editing another issue is disabled while
a draft exists. Drafts restore on restart; the last input can be lost if the
process is forcibly killed before its queued disk write finishes.
Local storage errors are shown in the UI.

## Verification
Backend: `python -m unittest discover -s server -v`.
Android: `./gradlew testDebugUnitTest connectedDebugAndroidTest`.
The instrumented test uses a real file-backed Room database and a fake REST API
to exercise offline CRUD, database reopen, reconnect, conflict preservation,
permanent validation errors and deletion synchronization.

Manual checks on an emulator:
1. Stop the backend; create and edit an issue; restart app and verify persistence.
2. Start backend and tap Sync; verify synchronized status.
3. Stop backend, edit and Sync; verify pending status and connection error.
4. Change a server record using PUT with its current version and a fresh
   mutationId. Edit its stale local copy; Sync must display a conflict.
5. Type a draft, rotate, leave/reopen app and force-stop/relaunch after allowing
   the disk write to finish. Verify all fields restore.
6. Delete offline; verify deletion remains pending; reconnect and verify it hides.

See ASSESSMENT.md for actual execution results and Git history.

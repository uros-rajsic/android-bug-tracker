# Implementation and verification report

Date: 2 December 2026. Educational native Android application with two Compose
screens: issue list and create/edit form. No authentication or cloud services.

## Important files
- app/src/main/java/com/example/bugtracker/MainActivity.kt: list, form and actions.
- Storage.kt in the same package: Issue entity, CRUD DAO, Room singleton and repository.
- Sync.kt: Retrofit interface and serialized synchronization.
- State.kt: ViewModel, persistent draft, WorkManager network constraint and retry.
- Validation.kt: required title and text bounds.
- server/server.py: standard-library HTTP server and SQLite persistence.
- server/test_server.py: backend storage and real HTTP tests.
- app/src/androidTest: file-backed Room/synchronization and draft tests.
- app/src/test: input boundary test.
- app/src/debug/AndroidManifest.xml: debug-only cleartext permission.
- README.md: build, run and verification instructions.

Each issue has a locally generated UUID, title, description, priority, status,
creation timestamp, integer server version, deletion flag, persistent sync status,
error, local revision and mutation UUID. Room is the local source of truth.
Writes are immediately local and enqueue work. Deletions use persistent tombstones
in both databases. Retrofit PUT uploads mutations; GET downloads all records.
Pending and error records are protected from downloads. A mutex serializes sync;
Room transactions protect acknowledgements against concurrent user edits.
Server version checks are transactional and stale writes return 409. Mutation
UUIDs allow safe replay after a lost response. No automatic overwrite or automatic
retry occurs for version conflicts or validation errors.

WorkManager requires CONNECTED and uses exponential backoff starting at 30 seconds
for IO errors, HTTP 408/429 and 5xx. Manual Sync also queues persistent work.
The ViewModel holds observable UI state. One unfinished draft is serialized to
private SharedPreferences through background disk writes and restores at startup.

## Actual Git history
The existing repository had no commits. Its origin was already configured to
https://github.com/uros-rajsic/android-bug-tracker.git. It was not reinitialized.

| Commit | Purpose |
| --- | --- |
| 50def1d | Initial Kotlin/Compose project on main |
| 33f6095 | Room entity, DAO, database and repository |
| 64973f6 | Merge feature/room-storage |
| 2cf157f | Python SQLite backend and Retrofit synchronization |
| 14ea61c | Merge feature/retrofit-sync |
| fccc4c4 | Two screens, draft storage, ViewModel and worker |
| 85095ff | Merge feature/state-management |
| ddad00e | Baseline tests, documentation, Room compatibility and connection cleanup |
| b276662 | Hotfix input validation and boundary tests |
| ae225b7 | Merge hotfix/input-validation |

Retained branches: main, feature/room-storage, feature/retrofit-sync,
feature/state-management, hotfix/input-validation.
Annotated v1.0 points to ddad00e. Annotated v1.1 points to ae225b7.
The v1.1 hotfix is a documented input validation improvement: titles limited to
120 characters and descriptions to 4000, checked on Android and server.
App versionCode/versionName are 2/1.1.

Git commands actually used (Git required its absolute Windows installation path):
git status --short; git branch -a; git log --oneline;
git add; git commit -m; git switch -c <feature>; git switch main;
git merge --no-ff <feature> -m <message>;
git tag -a v1.0 -m <message>; git tag -a v1.1 -m <message>.
Every feature was implemented and committed before its merge; tags were created
after successful testing. No history or test outcomes were fabricated.

## Actual test results
Environment: Windows, JDK 21.0.8, Android SDK 35, Gradle 8.11.1,
Python 3.14.7; Medium_Phone_API_37.0 emulator (Android 17).

v1.0: debug APK built; two instrumented tests passed; three Python tests passed.
The JVM test task had NO-SOURCE at this baseline.

v1.1: assembleDebug, testDebugUnitTest and connectedDebugAndroidTest succeeded.
One JVM test method and two instrumented test methods passed.
Four Python tests passed using python -m unittest discover -s server -v.
Backend tests exercise CRUD/tombstones, replay idempotency, stale versions,
invalid input, text boundaries and real HTTP responses 200, 409 and 422.
Android tests exercise offline create/edit/read, database close/reopen persistence,
reconnect upload, 503 and IO temporary failures, 409 preservation, 422 exclusion
from retries, deletion upload and draft restoration in a new ViewModel.
The fake API makes Android synchronization tests deterministic.

Observed failures and fixes: bundled Java 25 could not run this Gradle version,
so testing used installed JDK 21. Room 2.6.1 annotation processing failed and was
updated to 2.7.0. SQLite connections initially stayed open on Windows; explicit
close fixed test cleanup. Delayed diagnostic builds overlapped and corrupted
incremental caches; a clean build recovered them. Test compilation was corrected
for the transitive OkHttp API, and a draft test was corrected to return Unit.
These failed attempts are not reported as passing tests.

Installed and launched v1.1 on the emulator; list and create/edit form were
inspected through the device UI tools. Backend started on localhost port 8000.
Automatic approval rejected binding to all interfaces; changing to 127.0.0.1
kept access local and the revised startup was approved.

## Final publication and live checks
Push succeeded to the configured GitHub repository for main,
feature/room-storage, feature/retrofit-sync, feature/state-management,
hotfix/input-validation, v1.0 and v1.1. Command:
git push origin main feature/room-storage feature/retrofit-sync
feature/state-management hotfix/input-validation --tags.
Documentation commit a48058a followed the v1.1 release tag; subsequent
documentation-only updates record the final observed results.

Manual emulator check: typed "Emulator sync test" into a new draft,
force-stopped the app with adb shell am force-stop, relaunched with am start,
and observed the same title restored in the form. Tapping Save returned to
the list and displayed Synchronized through the live Retrofit/WorkManager/
Python path. This test record remains in the ignored local databases.
Rotation was not separately exercised by a UI test; draft restoration across
new ViewModel instances was covered by instrumentation.

## Limits
One active draft; background draft writes leave a small loss window if killed
before the write finishes. No conflict-resolution UI: conflicts retain local
data and require deliberate external reconciliation. Error deletion records stay
visible. Tombstones and mutation receipts are retained indefinitely. Full-list
download is appropriate for this small project, not a large dataset.
There is no authentication, pagination, schema migration history or release HTTPS
server. Release disallows local HTTP; the local demo uses debug.
WorkManager timing depends on Android scheduling; exact backoff timing has not
been measured. No physical-device or exhaustive configuration coverage is claimed.
The Python HTTP test passes but emits resource-cleanup warnings for HTTPError
objects. No user data or secrets are committed.

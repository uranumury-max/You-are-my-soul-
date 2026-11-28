# عالمنا الخاص — You Are My Soul

A native Android app built with Kotlin and Jetpack Compose. The product goal is a private, animated shared world for two participants (one owner and one partner), with an Arabic RTL interface and a stable nine-digit installation code used only for discovery—not authentication.

## Chosen architecture

The target design is cloud-first and offline-capable:
- A managed Supabase backend coordinates authenticated membership and synchronization.
- Each Android installation keeps local data so the app remains useful without a connection.
- A durable Room database contains the encrypted local snapshot, encrypted last-queued sync baseline, sync outbox, downloaded-event cache, and server cursor tables.
- Fourteen checked-in SQL migrations (001–014) define world membership, owner-approved join requests, per-account rate-limited device-code discovery, append-only events, private media storage, device public-key registration, owner-controlled recipient key envelopes, and restrictive RLS.
- Local snapshots use AES-256-GCM with Android Keystore protection. World content uses authenticated AES-GCM envelopes; installation-specific RSA-OAEP keys support owner-to-device world-key delivery. An approved member receives an encrypted initial snapshot, and field-level memory, garden, daily-answer, and settings changes are queued, encrypted, uploaded, downloaded, and deterministically replayed from the latest checkpoint in source. Settings events are explicit patches: concurrent edits to separate fields compose, while the same field follows server-sequence replay order (last accepted event wins); unit tests cover both cases.

## Privacy and release documentation

A step-by-step [release readiness checklist](docs/RELEASE_READINESS.md) separates CI success from required Supabase deployment, two-device acceptance, and release signing.

An Arabic privacy-policy draft is available at [`docs/PRIVACY_POLICY_DRAFT.md`](docs/PRIVACY_POLICY_DRAFT.md). It is not publication-ready until the responsible contact, deployed backend details, account/data deletion process, and store disclosures are finalized.

## Current implementation checkpoint

- Native Android/Compose scaffold with Arabic RTL UI, five primary bottom-navigation destinations, secondary messages/animation experiences inside the moments hub, animated transitions, starfield, and developer credit.
- Dedicated animation gallery with 21 distinct animated scene entries, UTC calendar-based progressive unlocking, persistent unlock progress, and personalized scene presentation; still requires visual/device acceptance testing.
- The supplied eight-screen visual reference now guides the cosmic home scene, relationship counter, compact five-item navigation, and discoverable secondary experiences; implementation details and physical-device visual acceptance criteria are recorded in [`docs/VISUAL_DESIGN_REFERENCE.md`](docs/VISUAL_DESIGN_REFERENCE.md).
- Local world snapshot persistence with versioned authenticated encryption and fail-closed migration.
- Stable local nine-digit device code plus a random per-installation UUID; code collisions are detected by the server and retried without changing the installation identity.
- Pairing challenge/HMAC primitives and JVM tests.
- Transport-neutral encrypted sync-event model and cursor validation tests.
- Decrypted-event validation for message, capsule, drawing, memory, daily-answer, garden, and settings payloads, with JVM unit tests for malformed and oversized data.
- Room sync outbox, downloaded-event cache, retry metadata, and monotonic cursor storage.
- AES-GCM world-content envelope bound to world/event/type/key-version metadata, with tamper and nonce tests.
- Android Keystore-wrapped per-world key vault; installation-specific RSA-OAEP public keys and owner-controlled encrypted key envelopes support delivery to approved member devices.
- Supabase SQL migrations 001–014 and backend security/deployment checklist (`docs/SUPABASE_DEPLOYMENT.md`).
- Android anonymous Supabase Auth session creation/refresh with encrypted Keystore-backed session persistence.
- Authenticated device registration, idempotent cloud-world provisioning, and local world-name metadata updates.
- Authenticated join-request submission, owner inbox, approve/decline actions, and requester status refresh.
- Authenticated append/fetch transport for versioned AES-GCM event envelopes, a bounded Room outbox/download coordinator, and automatic periodic synchronization with deterministic event replay.
- UI changes to memories, messages, drawing strokes and saved canvas versions, future capsules, garden flowers, daily answers, world name, and relationship start date are converted into separate encrypted events; they are no longer uploaded as whole-snapshot replacements.
- The Moments area includes a shared drawing board with selectable color palette, targeted undo, and up to 8 encrypted, restorable drawing versions, fixed-date future capsules, a daily question drawn from a 50-prompt Arabic collection, a relationship-day counter, and a guided conversation/reconciliation flow. Daily answers remain concealed in the interface until both participants have answered, then reveal together with an animation.
- Shared calendar calculations use UTC. The relationship counter follows the date chosen in settings; a separate owner-initialized shared journey date drives the 21-scene unlocks and the 7/10/12/15/20-day milestones, so a 136-day relationship can correctly display journey day 12. Home-screen sync copy distinguishes local encrypted persistence from cloud sync that still depends on backend setup and approved pairing.
- GitHub Actions workflow runs unit tests before building the debug APK; a custom adaptive heart-and-galaxy launcher icon is included.

## Product requirement still awaiting implementation

- A discreet owner-only master-code capability is represented in migration 013, with migration 014 additionally enforcing partner-only scene grants at the database layer: the owner sets one world-wide code, only a salted bcrypt verifier is stored server-side, attempts are rate-limited, successful verification unlocks all scenes for the active owner account only, and only that owner can grant an individual scene to the active partner; partner accounts can use grants they receive but cannot use the master code or grant scenes. Android source includes a concealed entry point and RPC flow; latest CI run #679 passed source, unit-test, APK-build, and secret-audit checks on `44d2df67`, including owner-only master authorization, UTC-midnight date rollover, persisted-progress/grant counting, periodic partner-grant refresh, and server-side enforcement that scene grants target only the active partner. Artifact `15273492301` (~10.06 MB); live Supabase deployment and two-device acceptance remain required before release.

## Not yet complete — do not treat as a working connected app

- No Supabase project has been provisioned and migrations 001–014 have not been applied to a live/staging backend. Auth, device registration, cloud-world creation, and pairing clients are present in source but have not been verified against a live backend.
- Android build configuration now accepts `SUPABASE_URL` and `SUPABASE_PUBLISHABLE_KEY` from Gradle properties or environment variables; the GitHub Actions build reads the matching repository secrets. Missing values leave cloud connectivity unconfigured rather than fabricating a successful connection. Secret/service-role keys are rejected by the runtime config validator.
- The encrypted world snapshot migrates safely from SharedPreferences into Room. An approved joining device receives an encrypted checkpoint, then applies ordered encrypted event updates. Local edits are persisted first and queued as encrypted field-level events; the encrypted snapshot, advanced baseline, and complete bounded outbox batch now commit in one Room transaction when connected; offline edits deliberately retain the previous encrypted baseline for recovery after process death.
- The encrypted event pipeline covers memories, messages, drawing strokes, future capsules, garden state, independent daily answers for both participants, a UTC-aligned animated daily surprise selected from a 50-activity Arabic deck, a drawing-to-animated-scene view, selected settings, and validated media metadata add/delete events. The shared photo album now has a document picker, bounded image import, client-side encryption before private upload, on-demand decrypted previews, and synchronized deletion of private media objects.
- Device public keys are registered per installation. The owner can rotate the world key: Android creates the next version, caches each recipient's exact RSA envelope locally so retries remain idempotent under migration 009, publishes to active devices, and asks migration 010 to activate only after server-side completeness checks. The app refreshes/imports the server-active envelope during synchronization, retains previous local keys for old encrypted records, and uses the active version for new events, snapshots, and media. This path is implemented in source and passed CI #672 build/unit/security-artifact checks; live Supabase deployment, two-device rotation/reconnect testing, and a tested lost-device recovery policy remain open.
- Join-request delivery and owner approval UI are implemented but remain unusable until the backend migrations are deployed and tested. Cross-device synchronization is implemented in source but has not yet been verified against a live Supabase project or two physical devices.
- Local sound/vibration controls are independently saved per phone and include a test action. The shared canvas has five Arabic-labeled colors; stroke undo removes the selected latest stroke by ID, preserving other-device additions during replay. Android Keystore AES/RSA key creation is serialized to avoid concurrent alias-generation races.
- The photo album source flow includes 20 MiB import limits, bounded in-memory previews, a 100-item cap, and confirmed member-scoped deletion. CI run #672 passed the current source/build/security checks; real upload/download/deletion and two-device behavior still require a configured Supabase project and integration testing. The drawing board and future-capsule synchronization also require live-backend validation.
- Confirmed Android CI successes include runs #275–#294, #298, #319–#321, #322, #325, #347, #358, #359, #362, #366, #371, #386, #387, #402, #404–#406, #408, #409, #411, #412, #414, #451–#454, #456, #459–#467, #471, #472, #473, #497, #576, #596, #617, #618, and #620, #632, #642, #644, and #651, #661, and #668. Run #677 is the latest full pass on `c809f800`: it validates all 14 migrations and product invariants, runs unit tests including owner unlock, accessible-scene counting with persisted progress, and periodic refresh of partner grants, builds the debug APK, audits it for privileged credentials, and uploads artifact `15273361826` (~10.06 MB). The gallery count now includes persisted progress as well as owner access and partner grants. Run #596 validates all 12 migrations and product invariants, runs unit tests, builds the debug APK, audits the package for privileged credentials, and uploads the artifact. Run #576 validates migration 012, compiles/tests the updated animated gallery, audits the debug APK for privileged credentials, and uploads the debug artifact. Recent checks cover encrypted media, separate daily answers, UTC question/surprise selection, 50-entry question and activity decks, immutable key handling, bounded sync pagination, world-scoped outbox reads, and the encrypted/restorable drawing-version history. Each listed success includes the build/test/audit/artifact stages appropriate to that workflow run.
- No final physical-device, offline/reconnect, abuse, and authorization test pass.

The nine-digit code is not a password. A device must authenticate, receive a fresh invitation/request, and be approved by the world owner. A visible success state must wait for a real server acknowledgement.

## Build

Open the repository in Android Studio and allow Gradle to sync, or use the GitHub Actions workflow under Actions → Android APK. This repository currently does not include a Gradle wrapper script, so ./gradlew is not available yet.


- Server event writes are designed to go through a membership-checked, idempotent, rate-limited Supabase RPC; its SQL migration is not yet deployed.


The shared world is strictly a couple space: one owner and one partner, enforced server-side by migration 012. It is not a multi-person group world.

# Supabase backend — deployment and security

The Android app uses a cloud-first, offline-capable private world for exactly two active participants: one owner and one partner. Each installation keeps an encrypted local copy; Supabase provides authenticated membership, key-envelope coordination, encrypted event sync, and private media storage.

## Current implementation state

- Migrations **001–014** are committed and validated by the repository's CI scripts.
- The migrations have **not** been applied to a live Supabase project.
- Android source implements anonymous Auth session restore, stable device registration, owner-approved pairing, per-device RSA-OAEP world-key envelopes, encrypted initial snapshot delivery, typed encrypted event sync, private encrypted media upload/download/delete, owner key rotation, and the owner master-code workflow.
- Live RLS/RPC/Storage behavior, owner-code setup and scene granting, reconnect behavior, and two-device acceptance remain unverified until a staging project is deployed and tested.
- Never display a connected/synchronized success state without a real server acknowledgement.

## Provisioning and secrets

1. Create a dedicated Supabase staging project; keep its database password outside Git and chat.
2. Enable anonymous sign-ins in Auth.
3. Apply migrations 001–014 in order using the sequence in [the Android deployment guide](../docs/SUPABASE_DEPLOYMENT.md).
4. Confirm the private `world-media` bucket and member-scoped policies are present. Migration 001 sets the storage limit; application code additionally limits the shared album to 100 items and 20 MiB per media file.
5. Supply only `SUPABASE_URL` and `SUPABASE_PUBLISHABLE_KEY` to local Gradle properties or GitHub Actions secrets.

The APK may contain the project URL and publishable/anon client key. Never embed a database password, service-role/secret key, JWT signing secret, or other privileged credential. RLS and server-side authorization remain mandatory.

## Pairing and world membership

1. Each installation registers a stable random installation UUID and a nine-digit discovery code using an authenticated RPC.
2. A partner submits the discovery code; the owner explicitly approves or declines the join request.
3. The server enforces **two active members maximum** under a serialized world-row lock. A third member must be rejected, including when join approvals race.
4. After approval, the owner publishes a separately encrypted world-key envelope for each registered active device and an encrypted initial snapshot. The approved device imports its own envelope and restores the snapshot.
5. A nine-digit code is a discovery identifier, not a password or identity proof. Do not trust a device solely because it knows the code or shares a Wi-Fi network.
6. Owner revocation blocks future server access. It cannot erase content already downloaded by the revoked device.

The database limits code lookups to five per authenticated account per ten-minute window. Add and monitor IP/device-level abuse controls at the Edge/API boundary before public launch.

## Encrypted event and media boundaries

- Encrypt private content on Android before it enters the durable sync outbox.
- Store authenticated ciphertext only in event payloads and private media objects; never place plaintext messages, memories, capsule contents, or image captions in metadata, object names, analytics, or logs.
- Bind AES-GCM content to world ID, event ID/type, and key version; use a fresh nonce for every encryption under the same key.
- Keep event IDs stable across retries. The append RPC is membership-checked and idempotent, and rejects event-ID payload collisions.
- Fetch events using the persisted server sequence cursor; reconnect and periodic sync recover missed pages.
- Upload media as encrypted binary data to a world-scoped path in the private bucket. Member-scoped policies govern read/insert/delete.
- Owner key rotation is implemented in Android source and requires active-device envelopes to be published before the server activates a new version. Live rotation and lost-device recovery still need acceptance testing.

## Owner master-code capability

Migration 014 restricts every scene grant to the active partner and blocks owner self-grants at the database layer. Migration 013 supports one owner-configured master code per world. The server stores only a salted bcrypt verifier, never the plaintext code; verification attempts are rate-limited. A verified owner account can unlock all 21 animation scenes and grant an individual scene to the active partner. The code is configured once, must satisfy the client/server format rules, and must not be hardcoded into the APK or repository.

## Required staging authorization tests

Use separate authenticated identities for the owner, partner, an unrelated account, and a third prospective member.

| Scenario | Expected result |
|---|---|
| Unauthenticated access | Denied |
| Unrelated account reads the world | No rows / denied |
| Active owner or partner reads permitted world data | Allowed |
| Third member join request is approved | Denied by the two-member cap |
| Concurrent join approvals exceed two active members | Impossible |
| Join request before owner approval | Pending only; no membership or world access |
| Owner declines request | No membership added |
| Active member appends a valid encrypted event | Allowed through the RPC |
| Client forges actor identity | Rejected; actor is derived from the session |
| Member edits/deletes an existing event directly | Denied |
| Member reads another world's media | Denied |
| Revoked member fetches future events/media | Denied |
| Same event ID and same payload retried | Original sequence returned; one event only |
| Same event ID with changed payload | Rejected |
| Owner configures master code twice | Second setup rejected |
| Wrong master-code attempts exceed the limit | Temporarily rate-limited |
| Owner verifies code and grants a scene to partner | Only authorized scene grant is recorded |
| Non-owner configures or grants owner capability | Denied |

Also test malformed UUIDs, invalid ciphertext and Base64, oversized requests, expired pairing challenges, device-key immutability, envelope immutability, old cursors, network loss during outbox upload, and app process death/restart.

## Remaining release gates

- Apply and review all 14 migrations on staging.
- Run the full owner/partner/third-party/revoked authorization matrix.
- Test pairing, snapshot restore, event/media sync, offline reconnect, owner-code setup/verification/grant, and key rotation on two physical Android devices.
- Define and test recovery for a lost or replaced device; device-bound Keystore keys do not automatically migrate.
- Review privacy policy, account/data deletion, support contact, and store disclosures.
- Create an external release-signing key and verify a signed APK/AAB on a physical device.
- Audit the release artifact for privileged credentials.

CI success verifies source-level checks and the Android build; it does not certify a deployed backend or live two-device behavior.

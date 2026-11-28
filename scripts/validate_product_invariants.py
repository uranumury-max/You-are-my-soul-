#!/usr/bin/env python3
"""Guard product-specific source invariants that SQL/Kotlin compilation alone cannot express."""
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]


def fail(message: str) -> None:
    print(f"FAIL product invariant: {message}", file=sys.stderr)
    raise SystemExit(1)


def main() -> int:
    migrations = sorted((ROOT / "supabase" / "migrations").glob("*.sql"))
    numbers = [int(re.match(r"^\d{8}(\d{4})_", path.name).group(1)) for path in migrations]
    if numbers != list(range(1, 15)):
        fail(f"expected ordered migrations 001–014, found {numbers}")

    gallery = (ROOT / "app/src/main/java/com/karam/youaremysoul/AnimationGallerySection.kt").read_text(encoding="utf-8")
    scene_metadata = len(re.findall(r'SoulScene\("', gallery))
    scene_branches = {int(value) for value in re.findall(r"^\s+(\d+) -> \{", gallery, re.MULTILINE)}
    if scene_metadata != 21 or scene_branches != set(range(1, 22)):
        fail(f"gallery must contain 21 scene definitions and 21 render branches; found {scene_metadata}, {sorted(scene_branches)}")

    gallery_progress = (ROOT / "app/src/main/java/com/karam/youaremysoul/AnimationUnlockProgress.kt").read_text(encoding="utf-8")
    if "calculateAccessibleAnimationCount" not in gallery_progress or "ownerMasterUnlocked" not in gallery_progress or "grantedScenes" not in gallery_progress:
        fail("gallery availability count must include owner unlocks and explicit scene grants")
    if "calculateAccessibleAnimationCount(unlocked, ownerMasterUnlocked, grantedScenes)" not in gallery:
        fail("gallery must display combined accessible scenes using its persisted unlock state")

    app = (ROOT / "app/src/main/java/com/karam/youaremysoul/SoulWorldApp.kt").read_text(encoding="utf-8")
    if "ownerMasterRepository.loadState(session, java.util.UUID.fromString(cloudId))" not in app:
        fail("periodic cloud sync must refresh partner scene grants without requiring a gallery restart")

    importer = (ROOT / "app/src/main/java/com/karam/youaremysoul/WorldMediaImporter.kt").read_text(encoding="utf-8")
    validator = (ROOT / "app/src/main/java/com/karam/youaremysoul/WorldEventValidation.kt").read_text(encoding="utf-8")
    expected_mimes = {"image/jpeg", "image/png", "image/webp"}
    for source, label in ((importer, "importer"), (validator, "event validator")):
        match = re.search(r"ALLOWED_MIME_TYPES\s*=\s*setOf\(([^)]*)\)", source)
        if label == "event validator":
            match = re.search(r"val allowedMime = mimeType in setOf\(([^)]*)\)", source)
        if not match:
            fail(f"could not find MIME allowlist in {label}")
        found = set(re.findall(r'"(image/[^"]+)"', match.group(1)))
        if found != expected_mimes:
            fail(f"{label} MIME allowlist mismatch: {sorted(found)}")

    limits = (ROOT / "app/src/main/java/com/karam/youaremysoul/WorldLimits.kt").read_text(encoding="utf-8")
    if not re.search(r"const val MAX_MEMBERS = 2", limits):
        fail("Android local member cap must match the two-person world")

    couple = (ROOT / "supabase/migrations/202611280012_two_member_couple_world.sql").read_text(encoding="utf-8")
    for required in ("v_active_count >= 2", "for update", "world_members_enforce_two_active", "two active participants"):
        if required not in couple.lower():
            fail(f"couple capacity migration missing invariant: {required}")

    master_code = (ROOT / "supabase/migrations/202611280013_owner_master_code.sql").read_text(encoding="utf-8").lower()
    for required in ("extensions.crypt", "extensions.gen_salt", "attempts > 5", "configure_owner_master_code", "verify_owner_master_code", "grant_owner_scene"):
        if required not in master_code:
            fail(f"owner master-code migration missing security feature: {required}")
    verify_fn = master_code.split("create or replace function public.verify_owner_master_code", 1)[1].split("$verify_owner_master_code$;", 1)[0]
    grant_fn = master_code.split("create or replace function public.grant_owner_scene", 1)[1].split("$grant_owner_scene$;", 1)[0]
    for function, label in ((verify_fn, "verification"), (grant_fn, "scene grant")):
        if "w.owner_id = auth.uid()" not in function or "m.member_role = 'owner'" not in function:
            fail(f"master-code {label} must be restricted to the active world owner")
    if re.search(r"\bcode\s+text\s+not null", master_code):
        fail("owner master code must never be stored as plaintext")


    grant_guard = (ROOT / "supabase/migrations/202611280014_owner_scene_grant_partner_only.sql").read_text(encoding="utf-8").lower()
    for required in ("enforce_owner_scene_grant_partner", "new.user_id", "new.granted_by", "member_role = 'member'", "w.owner_id = new.granted_by"):
        if required not in grant_guard:
            fail(f"scene-grant partner-only migration missing invariant: {required}")

    sync_coordinator = (ROOT / "app/src/main/java/com/karam/youaremysoul/WorldSyncCoordinator.kt").read_text(encoding="utf-8")
    if "localStore.hasPendingEvents(worldId)" not in sync_coordinator or "result.moreRemoteEventsAvailable" not in sync_coordinator:
        fail("remote replay must wait for pending local events and remaining remote pages")
    sync_database = (ROOT / "app/src/main/java/com/karam/youaremysoul/SyncDatabase.kt").read_text(encoding="utf-8")
    if "attemptCount <= :maxAttempts" not in sync_database:
        fail("capped outbox events must remain eligible for delayed retry rather than deadlocking sync")

    print("OK product invariants: 14 migrations, 21 scenes, image MIME parity, two-member world, hashed owner code, owner/grant gallery availability, pending-safe sync replay")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

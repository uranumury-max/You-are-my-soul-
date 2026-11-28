-- Restrict owner-granted scenes to the active partner. The owner account
-- must be the grantor; the target must be the active non-owner participant.

create or replace function public.enforce_owner_scene_grant_partner()
returns trigger
language plpgsql
security definer
set search_path = ''
as $enforce_owner_scene_grant_partner$
begin
    if not exists (
        select 1
          from public.worlds w
          join public.world_members owner_member
            on owner_member.world_id = w.id
           and owner_member.user_id = w.owner_id
           and owner_member.member_role = 'owner'
           and owner_member.revoked_at is null
          join public.world_members partner_member
            on partner_member.world_id = w.id
           and partner_member.user_id = new.user_id
           and partner_member.member_role = 'member'
           and partner_member.revoked_at is null
         where w.id = new.world_id
           and w.owner_id = new.granted_by
    ) then
        raise exception 'scene grants must target the active partner from the world owner'
            using errcode = '42501';
    end if;

    return new;
end;
$enforce_owner_scene_grant_partner$;

revoke all on function public.enforce_owner_scene_grant_partner() from public, anon, authenticated;

drop trigger if exists owner_scene_grant_partner_only on public.owner_scene_grants;
create trigger owner_scene_grant_partner_only
before insert or update of world_id, user_id, granted_by
on public.owner_scene_grants
for each row
execute function public.enforce_owner_scene_grant_partner();

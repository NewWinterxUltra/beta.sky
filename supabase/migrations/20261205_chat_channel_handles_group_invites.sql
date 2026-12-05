-- Applied to project ivvklbhmmzenpsowwhyk on 2026-12-05 as migration "chat_channel_handles_group_invites".

-- 1. groups: description column (client code already reads/writes it)
alter table public.chat_groups add column if not exists description text not null default '';

-- 2. channels: public @handle
alter table public.chat_channels add column if not exists handle text;
alter table public.chat_channels drop constraint if exists chat_channels_handle_format;
alter table public.chat_channels add constraint chat_channels_handle_format
  check (handle is null or handle ~ '^[a-z0-9_]{4,32}$');
create unique index if not exists chat_channels_handle_lower_unique on public.chat_channels (lower(handle));

-- 3. current username from the Supabase Auth session
create or replace function public.anonet_current_username()
returns text language sql stable security definer set search_path = public, pg_temp
as $$ select u.username from public.users u where u.auth_user_id = auth.uid() limit 1 $$;
revoke all on function public.anonet_current_username() from public, anon;
grant execute on function public.anonet_current_username() to authenticated;

-- 4. group invite links (only reachable through the functions below)
create table if not exists public.chat_group_invites (
  token text primary key,
  group_id uuid not null references public.chat_groups(id) on delete cascade,
  created_by text not null,
  created_at timestamptz not null default now(),
  revoked_at timestamptz
);
create index if not exists chat_group_invites_active_idx on public.chat_group_invites (group_id) where revoked_at is null;
alter table public.chat_group_invites enable row level security;
revoke all on table public.chat_group_invites from public, anon, authenticated;

create or replace function public.chat_group_invite_link(p_group uuid, p_reset boolean default false)
returns text language plpgsql security definer set search_path = public, pg_temp
as $$
declare v_me text := public.anonet_current_username(); v_token text;
begin
  if v_me is null then raise exception 'not_authenticated' using errcode = '28000'; end if;
  if not exists (select 1 from public.chat_groups g where g.id = p_group and g.owner = v_me) then
    raise exception 'not_owner' using errcode = '42501';
  end if;
  if p_reset then
    update public.chat_group_invites set revoked_at = now() where group_id = p_group and revoked_at is null;
  end if;
  select i.token into v_token from public.chat_group_invites i
   where i.group_id = p_group and i.revoked_at is null order by i.created_at desc limit 1;
  if v_token is null then
    v_token := replace(gen_random_uuid()::text, '-', '') || substr(replace(gen_random_uuid()::text, '-', ''), 1, 8);
    insert into public.chat_group_invites (token, group_id, created_by) values (v_token, p_group, v_me);
  end if;
  return v_token;
end $$;

create or replace function public.chat_group_invite_preview(p_token text)
returns table (group_id uuid, name text, avatar_url text, members bigint, is_member boolean)
language sql stable security definer set search_path = public, pg_temp
as $$
  select g.id, g.name, g.avatar_url,
         (select count(*) from public.chat_group_members m where m.group_id = g.id),
         exists (select 1 from public.chat_group_members m where m.group_id = g.id and m.username = public.anonet_current_username())
    from public.chat_group_invites i join public.chat_groups g on g.id = i.group_id
   where i.token = p_token and i.revoked_at is null
$$;

create or replace function public.chat_group_join(p_token text)
returns uuid language plpgsql security definer set search_path = public, pg_temp
as $$
declare v_me text := public.anonet_current_username(); v_group uuid;
begin
  if v_me is null then raise exception 'not_authenticated' using errcode = '28000'; end if;
  select i.group_id into v_group from public.chat_group_invites i where i.token = p_token and i.revoked_at is null;
  if v_group is null then raise exception 'invalid_invite' using errcode = 'P0002'; end if;
  insert into public.chat_group_members (group_id, username) values (v_group, v_me) on conflict do nothing;
  return v_group;
end $$;

revoke all on function public.chat_group_invite_link(uuid, boolean) from public, anon;
revoke all on function public.chat_group_invite_preview(text) from public, anon;
revoke all on function public.chat_group_join(text) from public, anon;
grant execute on function public.chat_group_invite_link(uuid, boolean) to authenticated;
grant execute on function public.chat_group_invite_preview(text) to authenticated;
grant execute on function public.chat_group_join(text) to authenticated;

-- 5. group membership: only the owner adds himself on creation, everyone else joins
--    through chat_group_join(). Reading and leaving keep working.
drop policy if exists "Public group members" on public.chat_group_members;
drop policy if exists chat_group_members_read on public.chat_group_members;
drop policy if exists chat_group_members_owner_insert on public.chat_group_members;
drop policy if exists chat_group_members_leave on public.chat_group_members;
create policy chat_group_members_read on public.chat_group_members for select using (true);
create policy chat_group_members_owner_insert on public.chat_group_members for insert to authenticated
  with check (username = public.anonet_current_username()
              and exists (select 1 from public.chat_groups g where g.id = group_id and g.owner = public.anonet_current_username()));
create policy chat_group_members_leave on public.chat_group_members for delete to authenticated
  using (username = public.anonet_current_username()
         or exists (select 1 from public.chat_groups g where g.id = group_id and g.owner = public.anonet_current_username()));

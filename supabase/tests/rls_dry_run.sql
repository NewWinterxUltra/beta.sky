-- Dry run: applies the lock-down migration, runs the RLS checks, then rolls everything back.
-- Paste into Supabase SQL Editor and run. Every line of the result should start with "ok".
begin;
-- Lock down row level security.
-- Applied to project ivvklbhmmzenpsowwhyk on 2026-12-05 as migration "lock_down_rls" (dry run: 43/43 checks ok).
-- Before this migration every table except a few had one policy "ALL ... using (true) with check (true)",
-- so anyone holding the public anon key could read private messages, read users.password / contact_email,
-- rewrite users.auth_user_id (and act as another user), delete other people's posts, groups and channels.
--
-- Rules after this migration:
--  * Public content (users' public columns, posts, comments, likes, stories, videos, channels) stays readable by everyone.
--  * Every write is tied to the caller: rows are created and removed only as yourself
--    (or by the owner of the post / video / group / channel they belong to).
--  * Private data (direct messages, group chats, drafts, reactions on private messages) is readable only by participants.
--  * Edge functions use the service role and are not affected.

-- ---------------------------------------------------------------- helpers
create or replace function public.anonet_is_admin()
returns boolean language sql stable security definer set search_path = public, pg_temp
as $$ select exists (select 1 from public.account_roles r where r.auth_user_id = auth.uid() and r.role = 'admin') $$;

create or replace function public.anonet_can_write()
returns boolean language sql stable security definer set search_path = public, pg_temp
as $$
  select exists (
    select 1 from public.users u
     where u.auth_user_id = auth.uid()
       and (u.ban_until is null or u.ban_until <= now())
       and (u.mute_until is null or u.mute_until <= now()))
$$;

create or replace function public.anonet_is_group_member(p_group uuid)
returns boolean language sql stable security definer set search_path = public, pg_temp
as $$ select exists (select 1 from public.chat_group_members m where m.group_id = p_group and m.username = public.anonet_current_username()) $$;

create or replace function public.anonet_is_group_owner(p_group uuid)
returns boolean language sql stable security definer set search_path = public, pg_temp
as $$ select exists (select 1 from public.chat_groups g where g.id = p_group and g.owner = public.anonet_current_username()) $$;

create or replace function public.anonet_is_channel_owner(p_channel uuid)
returns boolean language sql stable security definer set search_path = public, pg_temp
as $$ select exists (select 1 from public.chat_channels c where c.id = p_channel and c.owner = public.anonet_current_username()) $$;

create or replace function public.anonet_can_see_message(p_scope text, p_id uuid)
returns boolean language sql stable security definer set search_path = public, pg_temp
as $$
  select case p_scope
    when 'direct' then exists (select 1 from public.messages m where m.id = p_id
                                and public.anonet_current_username() in (m.sender, m.receiver))
    when 'group' then exists (select 1 from public.chat_group_messages m where m.id = p_id
                                and public.anonet_is_group_member(m.group_id))
    when 'channel' then exists (select 1 from public.chat_channel_messages m where m.id = p_id)
    else false end
$$;

-- the client already calls this, but it never existed, so video views were never counted
create or replace function public.anonet_increment_video_views(p_video_id uuid)
returns boolean language plpgsql volatile security definer set search_path = public, pg_temp
as $$
begin
  if auth.uid() is null then return false; end if;
  update public.videos set views = coalesce(views, 0) + 1 where id = p_video_id;
  return found;
end $$;

do $$
declare f text;
begin
  foreach f in array array[
    'anonet_is_admin()', 'anonet_can_write()', 'anonet_is_group_member(uuid)', 'anonet_is_group_owner(uuid)',
    'anonet_is_channel_owner(uuid)', 'anonet_can_see_message(text, uuid)', 'anonet_increment_video_views(uuid)'
  ] loop
    execute format('revoke all on function public.%s from public, anon', f);
    execute format('grant execute on function public.%s to authenticated', f);
  end loop;
end $$;

-- ---------------------------------------------------------------- moderation trigger
-- Same checks as before (identity, ban, mute, blocks), plus:
--  * the receiver of a direct message may set delivered_at / read_at (before, the identity check rejected it,
--    so delivered/read ticks never reached the sender);
--  * counter-only updates (views, likes, reposts) pass, which the view counter needs;
--  * on update, nobody may change who wrote a row or who it is addressed to.
create or replace function private.anonet_enforce_moderation()
returns trigger language plpgsql security definer set search_path = ''
as $function$
declare
  actor text;
  authenticated_name text;
  request_uid uuid := auth.uid();
  request_role text := coalesce(pg_catalog.current_setting('request.jwt.claim.role', true), '');
  muted timestamptz;
  banned timestamptz;
  free_cols text[];
begin
  if TG_OP = 'UPDATE' then
    if TG_TABLE_NAME = 'messages' then
      if NEW.sender is distinct from OLD.sender or NEW.receiver is distinct from OLD.receiver
         or NEW.created_at is distinct from OLD.created_at then
        raise exception 'ANONET_IMMUTABLE_FIELDS';
      end if;
      free_cols := array['delivered_at', 'read_at'];
    else
      if NEW.author_username is distinct from OLD.author_username then
        raise exception 'ANONET_IMMUTABLE_FIELDS';
      end if;
      free_cols := case TG_TABLE_NAME when 'videos' then array['views', 'likes']
                                      when 'posts' then array['likes', 'reposts']
                                      else array[]::text[] end;
    end if;
    if cardinality(free_cols) > 0 and (pg_catalog.to_jsonb(NEW) - free_cols) = (pg_catalog.to_jsonb(OLD) - free_cols) then
      return NEW;
    end if;
  end if;

  if request_uid is not null then
    select u.username into authenticated_name
      from public.users u where u.auth_user_id = request_uid limit 1;
    if authenticated_name is null then
      raise exception 'ANONET_PROFILE_REQUIRED';
    end if;
    if TG_TABLE_NAME = 'messages' then
      if lower(NEW.sender) <> lower(authenticated_name) then
        raise exception 'ANONET_IDENTITY_MISMATCH';
      end if;
    else
      if lower(NEW.author_username) <> lower(authenticated_name) then
        raise exception 'ANONET_IDENTITY_MISMATCH';
      end if;
    end if;
    actor := authenticated_name;
  elsif request_role not in ('service_role', 'postgres') then
    raise exception 'ANONET_AUTH_REQUIRED';
  elsif TG_TABLE_NAME = 'messages' then
    actor := NEW.sender;
  else
    actor := NEW.author_username;
  end if;

  select u.mute_until, u.ban_until into muted, banned
    from public.users u where lower(u.username) = lower(actor) limit 1;
  if banned is not null and banned > now() then
    raise exception 'ANONET_ACCOUNT_BANNED';
  end if;
  if muted is not null and muted > now() then
    raise exception 'ANONET_ACCOUNT_MUTED';
  end if;

  if TG_TABLE_NAME = 'messages' then
    if exists (
      select 1 from public.user_blocks b
      where (lower(b.blocker_username) = lower(NEW.sender) and lower(b.blocked_username) = lower(NEW.receiver))
         or (lower(b.blocker_username) = lower(NEW.receiver) and lower(b.blocked_username) = lower(NEW.sender))
    ) then
      raise exception 'ANONET_USER_BLOCKED';
    end if;
  end if;
  return NEW;
end;
$function$;

-- ---------------------------------------------------------------- users
drop policy if exists "Public users" on public.users;
drop policy if exists users_read on public.users;
drop policy if exists users_update_self_or_admin on public.users;
create policy users_read on public.users for select to anon, authenticated using (true);
-- own profile; admins may update moderation fields (guarded by anonet_protect_moderation_fields)
create policy users_update_self_or_admin on public.users for update to authenticated
  using (auth_user_id = auth.uid() or public.anonet_is_admin())
  with check (auth_user_id = auth.uid() or public.anonet_is_admin());
-- no insert / delete for clients: registration and account deletion go through the edge function
revoke all on table public.users from anon, authenticated;
grant select (id, username, bio, avatar, created_at, music_url, music_title, ban_until, mute_until, auth_user_id)
  on public.users to anon, authenticated;
grant update (bio, avatar, music_url, music_title, ban_until, mute_until, moderation_reason)
  on public.users to authenticated;

-- ---------------------------------------------------------------- posts and comments
drop policy if exists "Public posts" on public.posts;
drop policy if exists posts_read on public.posts;
drop policy if exists posts_insert_own on public.posts;
drop policy if exists posts_delete_own on public.posts;
create policy posts_read on public.posts for select to anon, authenticated using (true);
create policy posts_insert_own on public.posts for insert to authenticated
  with check (author_username = (select public.anonet_current_username()));
create policy posts_delete_own on public.posts for delete to authenticated
  using (author_username = (select public.anonet_current_username()));

drop policy if exists "Public comments" on public.comments;
drop policy if exists comments_read on public.comments;
drop policy if exists comments_insert_own on public.comments;
drop policy if exists comments_delete_own_or_post_author on public.comments;
create policy comments_read on public.comments for select to anon, authenticated using (true);
create policy comments_insert_own on public.comments for insert to authenticated
  with check (author_username = (select public.anonet_current_username()));
create policy comments_delete_own_or_post_author on public.comments for delete to authenticated
  using (author_username = (select public.anonet_current_username())
         or exists (select 1 from public.posts p where p.id = post_id and p.author_username = (select public.anonet_current_username())));

drop policy if exists "Public post_likes" on public.post_likes;
drop policy if exists post_likes_read on public.post_likes;
drop policy if exists post_likes_insert_own on public.post_likes;
drop policy if exists post_likes_delete_own_or_post_author on public.post_likes;
create policy post_likes_read on public.post_likes for select to anon, authenticated using (true);
create policy post_likes_insert_own on public.post_likes for insert to authenticated
  with check (username = (select public.anonet_current_username()));
create policy post_likes_delete_own_or_post_author on public.post_likes for delete to authenticated
  using (username = (select public.anonet_current_username())
         or exists (select 1 from public.posts p where p.id = post_id and p.author_username = (select public.anonet_current_username())));

drop policy if exists "Public post_reposts" on public.post_reposts;
drop policy if exists post_reposts_read on public.post_reposts;
drop policy if exists post_reposts_insert_own on public.post_reposts;
drop policy if exists post_reposts_delete_own_or_post_author on public.post_reposts;
create policy post_reposts_read on public.post_reposts for select to anon, authenticated using (true);
create policy post_reposts_insert_own on public.post_reposts for insert to authenticated
  with check (username = (select public.anonet_current_username()));
create policy post_reposts_delete_own_or_post_author on public.post_reposts for delete to authenticated
  using (username = (select public.anonet_current_username())
         or exists (select 1 from public.posts p where p.id = post_id and p.author_username = (select public.anonet_current_username())));

-- ---------------------------------------------------------------- stories, videos
drop policy if exists "Public stories" on public.stories;
drop policy if exists stories_read on public.stories;
drop policy if exists stories_insert_own on public.stories;
drop policy if exists stories_delete_own on public.stories;
create policy stories_read on public.stories for select to anon, authenticated using (true);
create policy stories_insert_own on public.stories for insert to authenticated
  with check (author_username = (select public.anonet_current_username()));
create policy stories_delete_own on public.stories for delete to authenticated
  using (author_username = (select public.anonet_current_username()));

drop policy if exists "Public videos" on public.videos;
drop policy if exists videos_read on public.videos;
drop policy if exists videos_insert_own on public.videos;
drop policy if exists videos_delete_own on public.videos;
create policy videos_read on public.videos for select to anon, authenticated using (true);
create policy videos_insert_own on public.videos for insert to authenticated
  with check (author_username = (select public.anonet_current_username()));
create policy videos_delete_own on public.videos for delete to authenticated
  using (author_username = (select public.anonet_current_username()));

drop policy if exists "Public video_likes" on public.video_likes;
drop policy if exists video_likes_read on public.video_likes;
drop policy if exists video_likes_insert_own on public.video_likes;
drop policy if exists video_likes_delete_own_or_video_author on public.video_likes;
create policy video_likes_read on public.video_likes for select to anon, authenticated using (true);
create policy video_likes_insert_own on public.video_likes for insert to authenticated
  with check (username = (select public.anonet_current_username()));
create policy video_likes_delete_own_or_video_author on public.video_likes for delete to authenticated
  using (username = (select public.anonet_current_username())
         or exists (select 1 from public.videos v where v.id = video_id and v.author_username = (select public.anonet_current_username())));

-- ---------------------------------------------------------------- direct messages
drop policy if exists "Public messages" on public.messages;
drop policy if exists messages_read_participants on public.messages;
drop policy if exists messages_insert_own on public.messages;
drop policy if exists messages_update_participants on public.messages;
drop policy if exists messages_delete_participants on public.messages;
create policy messages_read_participants on public.messages for select to authenticated
  using ((select public.anonet_current_username()) in (sender, receiver));
create policy messages_insert_own on public.messages for insert to authenticated
  with check (sender = (select public.anonet_current_username()));
-- sender edits text; receiver may only set delivered_at / read_at (enforced by the moderation trigger)
create policy messages_update_participants on public.messages for update to authenticated
  using ((select public.anonet_current_username()) in (sender, receiver))
  with check ((select public.anonet_current_username()) in (sender, receiver));
-- "clear chat" removes the conversation for both sides
create policy messages_delete_participants on public.messages for delete to authenticated
  using ((select public.anonet_current_username()) in (sender, receiver));

-- ---------------------------------------------------------------- groups
drop policy if exists "Public group chats" on public.chat_groups;
drop policy if exists chat_groups_read_members on public.chat_groups;
drop policy if exists chat_groups_insert_own on public.chat_groups;
drop policy if exists chat_groups_update_owner on public.chat_groups;
drop policy if exists chat_groups_delete_owner on public.chat_groups;
create policy chat_groups_read_members on public.chat_groups for select to authenticated
  using (owner = (select public.anonet_current_username()) or public.anonet_is_group_member(id));
create policy chat_groups_insert_own on public.chat_groups for insert to authenticated
  with check (owner = (select public.anonet_current_username()));
create policy chat_groups_update_owner on public.chat_groups for update to authenticated
  using (owner = (select public.anonet_current_username()))
  with check (owner = (select public.anonet_current_username()));
create policy chat_groups_delete_owner on public.chat_groups for delete to authenticated
  using (owner = (select public.anonet_current_username()));

-- member lists are visible to members only (was: to everyone)
drop policy if exists chat_group_members_read on public.chat_group_members;
create policy chat_group_members_read on public.chat_group_members for select to authenticated
  using (public.anonet_is_group_member(group_id) or public.anonet_is_group_owner(group_id));

drop policy if exists "Public group messages" on public.chat_group_messages;
drop policy if exists chat_group_messages_read_members on public.chat_group_messages;
drop policy if exists chat_group_messages_insert_members on public.chat_group_messages;
drop policy if exists chat_group_messages_update_own on public.chat_group_messages;
drop policy if exists chat_group_messages_delete_own_or_owner on public.chat_group_messages;
create policy chat_group_messages_read_members on public.chat_group_messages for select to authenticated
  using (public.anonet_is_group_member(group_id));
create policy chat_group_messages_insert_members on public.chat_group_messages for insert to authenticated
  with check (sender = (select public.anonet_current_username())
              and public.anonet_is_group_member(group_id) and (select public.anonet_can_write()));
create policy chat_group_messages_update_own on public.chat_group_messages for update to authenticated
  using (sender = (select public.anonet_current_username()))
  with check (sender = (select public.anonet_current_username()) and public.anonet_is_group_member(group_id));
create policy chat_group_messages_delete_own_or_owner on public.chat_group_messages for delete to authenticated
  using (sender = (select public.anonet_current_username()) or public.anonet_is_group_owner(group_id));

-- ---------------------------------------------------------------- channels
drop policy if exists "Public channels" on public.chat_channels;
drop policy if exists chat_channels_read on public.chat_channels;
drop policy if exists chat_channels_insert_own on public.chat_channels;
drop policy if exists chat_channels_update_owner on public.chat_channels;
drop policy if exists chat_channels_delete_owner on public.chat_channels;
create policy chat_channels_read on public.chat_channels for select to anon, authenticated using (true);
create policy chat_channels_insert_own on public.chat_channels for insert to authenticated
  with check (owner = (select public.anonet_current_username()));
create policy chat_channels_update_owner on public.chat_channels for update to authenticated
  using (owner = (select public.anonet_current_username()))
  with check (owner = (select public.anonet_current_username()));
create policy chat_channels_delete_owner on public.chat_channels for delete to authenticated
  using (owner = (select public.anonet_current_username()));

drop policy if exists "Public channel members" on public.chat_channel_members;
drop policy if exists chat_channel_members_read on public.chat_channel_members;
drop policy if exists chat_channel_members_insert on public.chat_channel_members;
drop policy if exists chat_channel_members_delete on public.chat_channel_members;
create policy chat_channel_members_read on public.chat_channel_members for select to authenticated using (true);
-- subscribe yourself, or the owner adds subscribers
create policy chat_channel_members_insert on public.chat_channel_members for insert to authenticated
  with check (username = (select public.anonet_current_username()) or public.anonet_is_channel_owner(channel_id));
create policy chat_channel_members_delete on public.chat_channel_members for delete to authenticated
  using (username = (select public.anonet_current_username()) or public.anonet_is_channel_owner(channel_id));

drop policy if exists "Public channel messages" on public.chat_channel_messages;
drop policy if exists chat_channel_messages_read on public.chat_channel_messages;
drop policy if exists chat_channel_messages_insert_owner on public.chat_channel_messages;
drop policy if exists chat_channel_messages_update_own on public.chat_channel_messages;
drop policy if exists chat_channel_messages_delete_own_or_owner on public.chat_channel_messages;
create policy chat_channel_messages_read on public.chat_channel_messages for select to authenticated using (true);
-- only the channel owner posts
create policy chat_channel_messages_insert_owner on public.chat_channel_messages for insert to authenticated
  with check (sender = (select public.anonet_current_username())
              and public.anonet_is_channel_owner(channel_id) and (select public.anonet_can_write()));
create policy chat_channel_messages_update_own on public.chat_channel_messages for update to authenticated
  using (sender = (select public.anonet_current_username()))
  with check (sender = (select public.anonet_current_username()));
create policy chat_channel_messages_delete_own_or_owner on public.chat_channel_messages for delete to authenticated
  using (sender = (select public.anonet_current_username()) or public.anonet_is_channel_owner(channel_id));

-- ---------------------------------------------------------------- drafts, reactions
drop policy if exists chat_drafts_all on public.chat_drafts;
drop policy if exists chat_drafts_own on public.chat_drafts;
create policy chat_drafts_own on public.chat_drafts for all to authenticated
  using (username = (select public.anonet_current_username()))
  with check (username = (select public.anonet_current_username()));

drop policy if exists chat_message_reactions_all on public.chat_message_reactions;
drop policy if exists chat_message_reactions_read on public.chat_message_reactions;
drop policy if exists chat_message_reactions_insert_own on public.chat_message_reactions;
drop policy if exists chat_message_reactions_delete_own on public.chat_message_reactions;
create policy chat_message_reactions_read on public.chat_message_reactions for select to authenticated
  using (public.anonet_can_see_message(scope, message_id));
create policy chat_message_reactions_insert_own on public.chat_message_reactions for insert to authenticated
  with check (user_name = (select public.anonet_current_username()) and public.anonet_can_see_message(scope, message_id));
create policy chat_message_reactions_delete_own on public.chat_message_reactions for delete to authenticated
  using (user_name = (select public.anonet_current_username()));

-- ---------------------------------------------------------------- table privileges
-- drafts and reactions never had select/insert/update/delete grants, so cloud drafts and message
-- reactions silently failed for everyone. Guests (anon) only read; nobody may truncate (it bypasses RLS).
revoke truncate, trigger, references on all tables in schema public from anon, authenticated;
revoke insert, update, delete on public.posts, public.comments, public.post_likes, public.post_reposts,
  public.stories, public.videos, public.video_likes, public.messages, public.chat_groups, public.chat_group_members,
  public.chat_group_messages, public.chat_channels, public.chat_channel_members, public.chat_channel_messages from anon;
grant select, insert, update, delete on public.chat_drafts, public.chat_message_reactions to authenticated;

-- ---------------------------------------------------------------- invite preview
-- a member who opens an old (reset) link still lands in the group instead of "invite is invalid"
create or replace function public.chat_group_invite_preview(p_token text)
returns table (group_id uuid, name text, avatar_url text, members bigint, is_member boolean)
language sql stable security definer set search_path = public, pg_temp
as $$
  select g.id, g.name, g.avatar_url,
         (select count(*) from public.chat_group_members m where m.group_id = g.id),
         public.anonet_is_group_member(g.id)
    from public.chat_group_invites i join public.chat_groups g on g.id = i.group_id
   where i.token = p_token and (i.revoked_at is null or public.anonet_is_group_member(g.id))
   limit 1
$$;
revoke all on function public.chat_group_invite_preview(text) from public, anon;
grant execute on function public.chat_group_invite_preview(text) to authenticated;

-- RLS smoke test. Run inside a transaction and roll back: it seeds rows and switches roles.
-- Prints one line per check: ok / FAIL.
create temp table rls_results(n serial, name text, outcome text);
grant all on rls_results to anon, authenticated;
grant usage on sequence rls_results_n_seq to anon, authenticated;

do $t$
declare
  a text; b text; c text; ua uuid; ub uuid; uc uuid;
  g uuid; ch uuid; dm uuid; gm uuid; p uuid; cm uuid; v uuid; tok text; n int; ok boolean; e text;
begin
  select username, auth_user_id into a, ua from public.users where auth_user_id is not null order by created_at limit 1;
  select username, auth_user_id into b, ub from public.users where auth_user_id is not null and username <> a order by created_at limit 1;
  select username, auth_user_id into c, uc from public.users where auth_user_id is not null and username not in (a, b) order by created_at limit 1;
  -- seed as service role
  perform set_config('request.jwt.claim.role', 'service_role', true);
  update public.users set ban_until = null, mute_until = null where username in (a, b, c);
  insert into public.chat_groups(name, owner) values ('rls test', a) returning id into g;
  insert into public.chat_group_members(group_id, username) values (g, a);
  insert into public.chat_group_messages(group_id, sender, text) values (g, a, 'secret') returning id into gm;
  insert into public.chat_channels(name, owner) values ('rls chan', a) returning id into ch;
  insert into public.messages(sender, receiver, text) values (a, b, 'dm secret') returning id into dm;
  insert into public.posts(author_username, content, likes, reposts, repost_from) values (a, 'rls post', 0, 0, '') returning id into p;
  insert into public.comments(post_id, author_username, text) values (p, c, 'c comment') returning id into cm;
  insert into public.videos(author_username, title, url, views) values (a, 'rls video', 'x', 0) returning id into v;
  insert into public.chat_drafts(username, conversation_key, content) values (a, 'rls:test', 'draft') on conflict do nothing;
  perform set_config('request.jwt.claim.role', '', true);

  -- helper: act as a user
  -- (inline: set role + claims)

  ---------------- as B (outsider of the group)
  perform set_config('request.jwt.claims', json_build_object('sub', ub, 'role', 'authenticated')::text, true);
  perform set_config('request.jwt.claim.sub', ub::text, true);
  execute 'set local role authenticated';

  select count(*) into n from public.chat_group_messages where group_id = g;
  insert into rls_results(name, outcome) values ('outsider cannot read group messages', case when n = 0 then 'ok' else 'FAIL '||n end);
  select count(*) into n from public.chat_groups where id = g;
  insert into rls_results(name, outcome) values ('outsider cannot see group', case when n = 0 then 'ok' else 'FAIL' end);
  begin insert into public.chat_group_messages(group_id, sender, text) values (g, b, 'x'); e := 'FAIL inserted';
  exception when others then e := 'ok'; end;
  insert into rls_results(name, outcome) values ('outsider cannot post to group', e);
  update public.chat_groups set owner = b where id = g; get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('outsider cannot take over group', case when n = 0 then 'ok' else 'FAIL' end);
  begin insert into public.chat_group_members(group_id, username) values (g, b); e := 'FAIL inserted';
  exception when others then e := 'ok'; end;
  insert into rls_results(name, outcome) values ('outsider cannot add self to group', e);

  select count(*) into n from public.messages where id = dm;
  insert into rls_results(name, outcome) values ('receiver reads dm', case when n = 1 then 'ok' else 'FAIL' end);
  update public.messages set read_at = now(), delivered_at = now() where id = dm; get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('receiver marks dm read', case when n = 1 then 'ok' else 'FAIL' end);
  begin update public.messages set text = 'forged' where id = dm; get diagnostics n = row_count; e := case when n = 0 then 'ok' else 'FAIL edited' end;
  exception when others then e := 'ok'; end;
  insert into rls_results(name, outcome) values ('receiver cannot edit dm text', e);
  begin insert into public.messages(sender, receiver, text) values (a, b, 'forged'); e := 'FAIL inserted';
  exception when others then e := 'ok'; end;
  insert into rls_results(name, outcome) values ('cannot send dm as someone else', e);

  begin update public.users set auth_user_id = ub where username = a; e := 'FAIL updated';
  exception when others then e := 'ok'; end;
  insert into rls_results(name, outcome) values ('cannot rewrite auth_user_id', e);
  update public.users set bio = 'hacked' where username = a; get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('cannot edit another profile', case when n = 0 then 'ok' else 'FAIL' end);
  begin update public.users set ban_until = now() + interval '1 day' where username = a; get diagnostics n = row_count; e := case when n = 0 then 'ok' else 'FAIL updated' end;
  exception when others then e := 'ok'; end;
  insert into rls_results(name, outcome) values ('cannot ban someone', e);
  begin perform password from public.users limit 1; e := 'FAIL read';
  exception when others then e := 'ok'; end;
  insert into rls_results(name, outcome) values ('cannot read password column', e);

  delete from public.posts where id = p; get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('cannot delete others post', case when n = 0 then 'ok' else 'FAIL' end);
  begin insert into public.chat_channel_messages(channel_id, sender, text) values (ch, b, 'x'); e := 'FAIL inserted';
  exception when others then e := 'ok'; end;
  insert into rls_results(name, outcome) values ('non-owner cannot post to channel', e);
  delete from public.chat_channels where id = ch; get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('cannot delete others channel', case when n = 0 then 'ok' else 'FAIL' end);
  insert into public.chat_channel_members(channel_id, username) values (ch, b); get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('can subscribe to channel', case when n = 1 then 'ok' else 'FAIL' end);
  begin insert into public.chat_channel_members(channel_id, username) values (ch, c); e := 'FAIL inserted';
  exception when others then e := 'ok'; end;
  insert into rls_results(name, outcome) values ('cannot subscribe someone else', e);
  select count(*) into n from public.chat_drafts where username = a;
  insert into rls_results(name, outcome) values ('cannot read others drafts', case when n = 0 then 'ok' else 'FAIL' end);
  insert into public.chat_drafts(username, conversation_key, content, updated_at) values (b, 'rls:own', 'mine', now())
    on conflict (username, conversation_key) do update set content = excluded.content; get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('can save own draft', case when n = 1 then 'ok' else 'FAIL' end);
  ok := public.anonet_increment_video_views(v);
  insert into rls_results(name, outcome) values ('video view counted', case when ok then 'ok' else 'FAIL' end);
  insert into public.chat_message_reactions(scope, message_id, user_name, emoji) values ('direct', dm, b, '👍'); get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('receiver reacts on dm', case when n = 1 then 'ok' else 'FAIL' end);
  select count(*) into n from public.posts where id = p;
  insert into rls_results(name, outcome) values ('posts readable', case when n = 1 then 'ok' else 'FAIL' end);

  ---------------- as A (group owner)
  execute 'reset role';
  perform set_config('request.jwt.claims', json_build_object('sub', ua, 'role', 'authenticated')::text, true);
  perform set_config('request.jwt.claim.sub', ua::text, true);
  execute 'set local role authenticated';
  tok := public.chat_group_invite_link(g, false);
  insert into rls_results(name, outcome) values ('owner gets invite link', case when length(tok) = 40 then 'ok' else 'FAIL' end);
  update public.chat_groups set description = 'd' where id = g; get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('owner edits group', case when n = 1 then 'ok' else 'FAIL' end);
  insert into public.chat_channel_messages(channel_id, sender, text) values (ch, a, 'post'); get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('owner posts to channel', case when n = 1 then 'ok' else 'FAIL' end);
  delete from public.comments where id = cm; get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('post author deletes comment on own post', case when n = 1 then 'ok' else 'FAIL' end);
  update public.users set bio = bio where auth_user_id = ua; get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('edit own profile', case when n = 1 then 'ok' else 'FAIL' end);
  select count(*) into n from public.messages where id = dm and read_at is not null;
  insert into rls_results(name, outcome) values ('sender sees read tick', case when n = 1 then 'ok' else 'FAIL' end);
  update public.messages set text = 'edited', edited_at = now() where id = dm; get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('sender edits dm', case when n = 1 then 'ok' else 'FAIL' end);
  select count(*) into n from public.chat_message_reactions where message_id = dm;
  insert into rls_results(name, outcome) values ('sender sees reaction', case when n = 1 then 'ok' else 'FAIL' end);

  ---------------- as C: join by link
  execute 'reset role';
  perform set_config('request.jwt.claims', json_build_object('sub', uc, 'role', 'authenticated')::text, true);
  perform set_config('request.jwt.claim.sub', uc::text, true);
  execute 'set local role authenticated';
  select count(*) into n from public.messages where id = dm;
  insert into rls_results(name, outcome) values ('third party cannot read dm', case when n = 0 then 'ok' else 'FAIL' end);
  select count(*) into n from public.chat_message_reactions where message_id = dm;
  insert into rls_results(name, outcome) values ('third party cannot see dm reaction', case when n = 0 then 'ok' else 'FAIL' end);
  perform public.chat_group_join(tok);
  select count(*) into n from public.chat_group_messages where group_id = g;
  insert into rls_results(name, outcome) values ('joined member reads group', case when n = 1 then 'ok' else 'FAIL' end);
  insert into public.chat_group_messages(group_id, sender, text) values (g, c, 'hi') returning id into gm; get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('joined member posts to group', case when n = 1 then 'ok' else 'FAIL' end);
  select count(*) into n from public.chat_group_members where group_id = g;
  insert into rls_results(name, outcome) values ('member sees member list', case when n = 2 then 'ok' else 'FAIL '||n end);
  delete from public.chat_group_members where group_id = g and username = c; get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('member leaves group', case when n = 1 then 'ok' else 'FAIL' end);

  ---------------- anon
  execute 'reset role';
  perform set_config('request.jwt.claims', json_build_object('role', 'anon')::text, true);
  perform set_config('request.jwt.claim.sub', '', true);
  execute 'set local role anon';
  select count(*) into n from public.posts where id = p;
  insert into rls_results(name, outcome) values ('anon reads posts', case when n = 1 then 'ok' else 'FAIL' end);
  select count(*) into n from public.users;
  insert into rls_results(name, outcome) values ('anon reads public users', case when n > 0 then 'ok' else 'FAIL' end);
  select count(*) into n from public.messages;
  insert into rls_results(name, outcome) values ('anon cannot read dms', case when n = 0 then 'ok' else 'FAIL' end);
  begin perform contact_email from public.users limit 1; e := 'FAIL read';
  exception when others then e := 'ok'; end;
  insert into rls_results(name, outcome) values ('anon cannot read emails', e);
  begin delete from public.posts where id = p; get diagnostics n = row_count; e := case when n = 0 then 'ok' else 'FAIL deleted' end;
  exception when others then e := 'ok'; end;
  insert into rls_results(name, outcome) values ('anon cannot delete posts', e);
  begin insert into public.posts(author_username, content) values (a, 'anon post'); e := 'FAIL inserted';
  exception when others then e := 'ok'; end;
  insert into rls_results(name, outcome) values ('anon cannot publish', e);
  execute 'reset role';
end $t$;

select string_agg(outcome || '  ' || name, E'\n' order by n) as results from rls_results;

rollback;

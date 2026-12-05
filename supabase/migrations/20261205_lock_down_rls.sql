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

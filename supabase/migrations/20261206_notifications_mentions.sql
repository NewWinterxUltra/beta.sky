-- Уведомления (лайки, комментарии, репосты, упоминания) создаются только триггерами.
create table if not exists public.notifications(
 id uuid primary key default gen_random_uuid(),
 recipient text not null,
 actor text not null,
 kind text not null check (kind in ('like','comment','repost','mention','follow')),
 ref_kind text not null default 'post' check (ref_kind in ('post','video','meme','user')),
 ref_id uuid,
 snippet text not null default '',
 created_at timestamptz not null default now(),
 read_at timestamptz);
create index if not exists notifications_recipient_idx on public.notifications(recipient, created_at desc);
create index if not exists notifications_ref_idx on public.notifications(ref_id);
alter table public.notifications enable row level security;
create policy notifications_own_select on public.notifications for select to authenticated using (recipient=(select public.anonet_current_username()));
create policy notifications_own_update on public.notifications for update to authenticated using (recipient=(select public.anonet_current_username())) with check (recipient=(select public.anonet_current_username()));
create policy notifications_own_delete on public.notifications for delete to authenticated using (recipient=(select public.anonet_current_username()));
revoke all on public.notifications from anon, authenticated;
grant select, delete on public.notifications to authenticated;
grant update (read_at) on public.notifications to authenticated;

create or replace function private.anonet_notify(r text, a text, k text, rk text, rid uuid, snip text) returns void
language plpgsql security definer set search_path = '' as $f$
begin
  if r is null or a is null or lower(r) = lower(a) then return; end if;
  if exists (select 1 from public.user_blocks b where lower(b.blocker_username) = lower(r) and lower(b.blocked_username) = lower(a)) then return; end if;
  if k in ('like','repost','follow') and exists (select 1 from public.notifications n where n.recipient = r and n.actor = a and n.kind = k and n.ref_id is not distinct from rid) then return; end if;
  insert into public.notifications(recipient, actor, kind, ref_kind, ref_id, snippet) values (r, a, k, rk, rid, left(coalesce(snip, ''), 120));
end $f$;

create or replace function private.anonet_mentions(a text, body text, rk text, rid uuid, skip text) returns void
language plpgsql security definer set search_path = '' as $f$
declare m text; u text;
begin
  if body is null or position('@' in body) = 0 then return; end if;
  for m in select distinct lower(x[1]) from regexp_matches(body, '@([A-Za-z0-9_]{3,20})', 'g') as x loop
    select username into u from public.users where lower(username) = m limit 1;
    if u is not null and (skip is null or lower(u) <> lower(skip)) then
      perform private.anonet_notify(u, a, 'mention', rk, rid, body);
    end if;
  end loop;
end $f$;

-- лайки и репосты
create or replace function private.anonet_notif_like() returns trigger language plpgsql security definer set search_path = '' as $f$
declare au text; sn text; k text := case TG_ARGV[1] when 'repost' then 'repost' else 'like' end;
begin
  if TG_ARGV[0] = 'post' then select author_username, content into au, sn from public.posts where id = NEW.post_id; perform private.anonet_notify(au, NEW.username, k, 'post', NEW.post_id, sn);
  elsif TG_ARGV[0] = 'video' then select author_username, title into au, sn from public.videos where id = NEW.video_id; perform private.anonet_notify(au, NEW.username, k, 'video', NEW.video_id, sn);
  else select author_username, title into au, sn from public.memes where id = NEW.meme_id; perform private.anonet_notify(au, NEW.username, k, 'meme', NEW.meme_id, sn); end if;
  return null;
end $f$;
-- комментарии
create or replace function private.anonet_notif_comment() returns trigger language plpgsql security definer set search_path = '' as $f$
declare au text; rid uuid;
begin
  if TG_ARGV[0] = 'post' then rid := NEW.post_id; select author_username into au from public.posts where id = rid;
  elsif TG_ARGV[0] = 'video' then rid := NEW.video_id; select author_username into au from public.videos where id = rid;
  else rid := NEW.meme_id; select author_username into au from public.memes where id = rid; end if;
  perform private.anonet_notify(au, NEW.author_username, 'comment', TG_ARGV[0], rid, NEW.text);
  perform private.anonet_mentions(NEW.author_username, NEW.text, TG_ARGV[0], rid, au);
  return null;
end $f$;
create or replace function private.anonet_notif_post_mentions() returns trigger language plpgsql security definer set search_path = '' as $f$
begin perform private.anonet_mentions(NEW.author_username, NEW.content, 'post', NEW.id, null); return null; end $f$;
create or replace function private.anonet_notif_cleanup_ref() returns trigger language plpgsql security definer set search_path = '' as $f$
begin delete from public.notifications where ref_id = OLD.id; return null; end $f$;
revoke all on function private.anonet_notify(text,text,text,text,uuid,text), private.anonet_mentions(text,text,text,uuid,text), private.anonet_notif_like(), private.anonet_notif_comment(), private.anonet_notif_post_mentions(), private.anonet_notif_cleanup_ref() from public, anon, authenticated;

create trigger anonet_notif_post_likes after insert on public.post_likes for each row execute function private.anonet_notif_like('post','like');
create trigger anonet_notif_post_reposts after insert on public.post_reposts for each row execute function private.anonet_notif_like('post','repost');
create trigger anonet_notif_video_likes after insert on public.video_likes for each row execute function private.anonet_notif_like('video','like');
create trigger anonet_notif_meme_likes after insert on public.meme_likes for each row execute function private.anonet_notif_like('meme','like');
create trigger anonet_notif_meme_reposts after insert on public.meme_reposts for each row execute function private.anonet_notif_like('meme','repost');
create trigger anonet_notif_comments after insert on public.comments for each row execute function private.anonet_notif_comment('post');
create trigger anonet_notif_video_comments after insert on public.video_comments for each row execute function private.anonet_notif_comment('video');
create trigger anonet_notif_meme_comments after insert on public.meme_comments for each row execute function private.anonet_notif_comment('meme');
create trigger anonet_notif_posts after insert on public.posts for each row execute function private.anonet_notif_post_mentions();
create trigger anonet_notif_clean_posts after delete on public.posts for each row execute function private.anonet_notif_cleanup_ref();
create trigger anonet_notif_clean_videos after delete on public.videos for each row execute function private.anonet_notif_cleanup_ref();
create trigger anonet_notif_clean_memes after delete on public.memes for each row execute function private.anonet_notif_cleanup_ref();

create or replace function private.anonet_cleanup_user_extras() returns trigger language plpgsql security definer set search_path = '' as $f$
begin
  delete from public.video_comments where author_username = OLD.username;
  delete from public.saved_items where username = OLD.username;
  delete from public.meme_comments where author_username = OLD.username;
  delete from public.meme_likes where username = OLD.username;
  delete from public.meme_reposts where username = OLD.username;
  delete from public.memes where author_username = OLD.username;
  delete from public.notifications where recipient = OLD.username or actor = OLD.username;
  return OLD;
end $f$;

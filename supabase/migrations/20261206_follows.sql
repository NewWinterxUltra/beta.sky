create table if not exists public.follows(
 id uuid primary key default gen_random_uuid(),
 follower text not null,
 following text not null,
 created_at timestamptz not null default now(),
 constraint follows_not_self check (lower(follower) <> lower(following)),
 constraint follows_unique unique (follower, following));
create index if not exists follows_following_idx on public.follows(following);
alter table public.follows enable row level security;
create policy follows_read on public.follows for select to anon, authenticated using (true);
create policy follows_insert_own on public.follows for insert to authenticated with check (follower=(select public.anonet_current_username()) and (select public.anonet_can_write()));
create policy follows_delete_own on public.follows for delete to authenticated using (follower=(select public.anonet_current_username()));
revoke all on public.follows from anon, authenticated;
grant select on public.follows to anon, authenticated;
grant insert, delete on public.follows to authenticated;

create or replace function private.anonet_notif_follow() returns trigger language plpgsql security definer set search_path = '' as $f$
begin perform private.anonet_notify(NEW.following, NEW.follower, 'follow', 'user', null, ''); return null; end $f$;
revoke all on function private.anonet_notif_follow() from public, anon, authenticated;
create trigger anonet_notif_follows after insert on public.follows for each row execute function private.anonet_notif_follow();

create or replace function private.anonet_cleanup_user_extras() returns trigger language plpgsql security definer set search_path = '' as $f$
begin
  delete from public.video_comments where author_username = OLD.username;
  delete from public.saved_items where username = OLD.username;
  delete from public.meme_comments where author_username = OLD.username;
  delete from public.meme_likes where username = OLD.username;
  delete from public.meme_reposts where username = OLD.username;
  delete from public.memes where author_username = OLD.username;
  delete from public.notifications where recipient = OLD.username or actor = OLD.username;
  delete from public.follows where follower = OLD.username or following = OLD.username;
  return OLD;
end $f$;

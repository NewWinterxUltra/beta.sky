-- Активный групповой звонок: одна строка на группу. Участники живут в Realtime presence, здесь только «звонок идёт».
create table if not exists public.group_calls(
 group_id uuid primary key references public.chat_groups(id) on delete cascade,
 started_by text not null,
 video boolean not null default false,
 started_at timestamptz not null default now());
alter table public.group_calls enable row level security;
create policy group_calls_member_select on public.group_calls for select to authenticated using ((select public.anonet_is_group_member(group_id)));
create policy group_calls_member_insert on public.group_calls for insert to authenticated with check (
 (select public.anonet_is_group_member(group_id)) and started_by = (select public.anonet_current_username()) and (select public.anonet_can_write()));
create policy group_calls_member_delete on public.group_calls for delete to authenticated using ((select public.anonet_is_group_member(group_id)));
revoke all on public.group_calls from anon, authenticated;
grant select, insert, delete on public.group_calls to authenticated;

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
  delete from public.poll_votes where username = OLD.username;
  delete from public.chat_pins where username = OLD.username;
  delete from public.content_views where viewer = OLD.username;
  delete from public.reports where reporter = OLD.username;
  delete from public.group_calls where started_by = OLD.username;
  return OLD;
end $f$;

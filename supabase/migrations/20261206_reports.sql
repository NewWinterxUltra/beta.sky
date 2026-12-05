create table if not exists public.reports(
 id uuid primary key default gen_random_uuid(),
 reporter text not null,
 post_id uuid not null references public.posts(id) on delete cascade,
 reason text not null check (reason in ('spam','abuse','nsfw','other')),
 note text not null default '' check (char_length(note) <= 300),
 status text not null default 'open' check (status in ('open','resolved')),
 resolved_by text,
 created_at timestamptz not null default now(),
 unique(reporter, post_id));
create index if not exists reports_status_idx on public.reports(status, created_at desc);
alter table public.reports enable row level security;
create policy reports_insert_own on public.reports for insert to authenticated with check (
 reporter = (select public.anonet_current_username()) and (select public.anonet_can_write()) and status = 'open' and resolved_by is null
 and exists(select 1 from public.posts p where p.id = post_id and p.author_username <> reporter));
create policy reports_admin_select on public.reports for select to authenticated using ((select public.anonet_is_admin()));
create policy reports_admin_update on public.reports for update to authenticated using ((select public.anonet_is_admin())) with check ((select public.anonet_is_admin()));
create policy reports_admin_delete on public.reports for delete to authenticated using ((select public.anonet_is_admin()));
revoke all on public.reports from anon, authenticated;
grant insert (reporter, post_id, reason, note) on public.reports to authenticated;
grant select, delete on public.reports to authenticated;
grant update (status, resolved_by) on public.reports to authenticated;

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
  return OLD;
end $f$;

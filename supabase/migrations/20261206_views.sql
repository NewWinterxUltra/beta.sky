create table if not exists public.content_views(
 kind text not null check (kind in ('post','chanmsg')),
 item_id uuid not null,
 viewer text not null,
 created_at timestamptz not null default now(),
 primary key (item_id, viewer));
create index if not exists content_views_viewer_idx on public.content_views(viewer);
alter table public.content_views enable row level security;
revoke all on public.content_views from anon, authenticated;

create or replace function public.anonet_view_counts(p_ids uuid[]) returns table(item_id uuid, n bigint)
language sql stable security definer set search_path = '' as $f$
  select v.item_id, count(*) from public.content_views v where v.item_id = any(p_ids[1:200]) group by 1
$f$;
create or replace function public.anonet_register_views(p_kind text, p_ids uuid[]) returns void
language plpgsql security definer set search_path = '' as $f$
declare me text := public.anonet_current_username();
begin
  if me is null or p_kind not in ('post','chanmsg') then return; end if;
  if p_kind = 'post' then
    insert into public.content_views(kind, item_id, viewer)
    select 'post', p.id, me from public.posts p where p.id = any(p_ids[1:50]) and p.author_username <> me
    on conflict do nothing;
  else
    insert into public.content_views(kind, item_id, viewer)
    select 'chanmsg', m.id, me from public.chat_channel_messages m
    where m.id = any(p_ids[1:50]) and m.sender <> me
      and exists(select 1 from public.chat_channel_members cm where cm.channel_id = m.channel_id and cm.username = me)
    on conflict do nothing;
  end if;
end $f$;
revoke all on function public.anonet_view_counts(uuid[]), public.anonet_register_views(text, uuid[]) from public;
grant execute on function public.anonet_view_counts(uuid[]) to anon, authenticated;
grant execute on function public.anonet_register_views(text, uuid[]) to authenticated;

create or replace function private.anonet_views_cleanup_item() returns trigger language plpgsql security definer set search_path = '' as $f$
begin delete from public.content_views where item_id = OLD.id; return null; end $f$;
revoke all on function private.anonet_views_cleanup_item() from public, anon, authenticated;
create trigger anonet_views_clean_posts after delete on public.posts for each row execute function private.anonet_views_cleanup_item();
create trigger anonet_views_clean_msgs after delete on public.chat_channel_messages for each row execute function private.anonet_views_cleanup_item();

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
  return OLD;
end $f$;

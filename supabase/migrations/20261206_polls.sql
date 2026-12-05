create table if not exists public.polls(
 id uuid primary key default gen_random_uuid(),
 post_id uuid references public.posts(id) on delete cascade,
 message_id uuid references public.chat_channel_messages(id) on delete cascade,
 question text not null check (char_length(question) between 1 and 200),
 options text[] not null check (array_length(options,1) between 2 and 6),
 counts int[] not null default '{}',
 created_by text not null,
 created_at timestamptz not null default now(),
 constraint polls_one_parent check ((post_id is not null)::int + (message_id is not null)::int = 1));
create unique index if not exists polls_post_uidx on public.polls(post_id) where post_id is not null;
create unique index if not exists polls_msg_uidx on public.polls(message_id) where message_id is not null;
create table if not exists public.poll_votes(
 id uuid primary key default gen_random_uuid(),
 poll_id uuid not null references public.polls(id) on delete cascade,
 username text not null,
 option_idx smallint not null check (option_idx between 0 and 5),
 created_at timestamptz not null default now(),
 unique(poll_id, username));
create index if not exists poll_votes_user_idx on public.poll_votes(username);
alter table public.polls enable row level security;
alter table public.poll_votes enable row level security;
create policy polls_read on public.polls for select to anon, authenticated using (
 exists(select 1 from public.posts p where p.id = polls.post_id) or exists(select 1 from public.chat_channel_messages m where m.id = polls.message_id));
create policy polls_insert_own on public.polls for insert to authenticated with check (
 created_by = (select public.anonet_current_username()) and (select public.anonet_can_write()) and (
  (post_id is not null and exists(select 1 from public.posts p where p.id = post_id and p.author_username = created_by))
  or (message_id is not null and exists(select 1 from public.chat_channel_messages m where m.id = message_id and m.sender = created_by))));
create policy poll_votes_read_own on public.poll_votes for select to authenticated using (username = (select public.anonet_current_username()));
create policy poll_votes_insert_own on public.poll_votes for insert to authenticated with check (
 username = (select public.anonet_current_username()) and (select public.anonet_can_write())
 and exists(select 1 from public.polls p where p.id = poll_id and option_idx < array_length(p.options,1)));
create policy poll_votes_delete_own on public.poll_votes for delete to authenticated using (username = (select public.anonet_current_username()));
revoke all on public.polls, public.poll_votes from anon, authenticated;
grant select on public.polls to anon, authenticated;
grant insert on public.polls to authenticated;
grant select, insert, delete on public.poll_votes to authenticated;

create or replace function private.anonet_poll_init() returns trigger language plpgsql set search_path = '' as $f$
begin NEW.counts := array_fill(0, array[array_length(NEW.options,1)]); return NEW; end $f$;
create trigger anonet_poll_init before insert on public.polls for each row execute function private.anonet_poll_init();
create or replace function private.anonet_poll_count() returns trigger language plpgsql security definer set search_path = '' as $f$
begin
  if TG_OP = 'INSERT' then
    update public.polls set counts[NEW.option_idx+1] = counts[NEW.option_idx+1] + 1 where id = NEW.poll_id;
  else
    update public.polls set counts[OLD.option_idx+1] = greatest(0, counts[OLD.option_idx+1] - 1) where id = OLD.poll_id;
  end if;
  return null;
end $f$;
revoke all on function private.anonet_poll_init(), private.anonet_poll_count() from public, anon, authenticated;
create trigger anonet_poll_count after insert or delete on public.poll_votes for each row execute function private.anonet_poll_count();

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
  return OLD;
end $f$;

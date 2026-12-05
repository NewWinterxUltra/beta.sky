create table if not exists public.chat_channel_pins(
 channel_id uuid primary key references public.chat_channels(id) on delete cascade,
 message_id uuid not null references public.chat_channel_messages(id) on delete cascade,
 pinned_by text not null,
 created_at timestamptz not null default now());
alter table public.chat_channel_pins enable row level security;
create policy chpins_read on public.chat_channel_pins for select to anon, authenticated using (exists(select 1 from public.chat_channel_messages m where m.id = chat_channel_pins.message_id));
create policy chpins_insert on public.chat_channel_pins for insert to authenticated with check ((select public.anonet_channel_can(channel_id,'info')) and pinned_by = (select public.anonet_current_username()) and exists(select 1 from public.chat_channel_messages m where m.id = message_id and m.channel_id = chat_channel_pins.channel_id));
create policy chpins_update on public.chat_channel_pins for update to authenticated using ((select public.anonet_channel_can(channel_id,'info'))) with check ((select public.anonet_channel_can(channel_id,'info')) and pinned_by = (select public.anonet_current_username()) and exists(select 1 from public.chat_channel_messages m where m.id = message_id and m.channel_id = chat_channel_pins.channel_id));
create policy chpins_delete on public.chat_channel_pins for delete to authenticated using ((select public.anonet_channel_can(channel_id,'info')));
revoke all on public.chat_channel_pins from anon, authenticated;
grant select on public.chat_channel_pins to anon, authenticated;
grant insert, delete on public.chat_channel_pins to authenticated;
grant update (message_id, pinned_by, created_at) on public.chat_channel_pins to authenticated;

create table if not exists public.chat_pins(
 id uuid primary key default gen_random_uuid(),
 username text not null,
 pin_key text not null check (char_length(pin_key) between 4 and 80),
 created_at timestamptz not null default now(),
 unique(username, pin_key));
alter table public.chat_pins enable row level security;
create policy chat_pins_own_select on public.chat_pins for select to authenticated using (username = (select public.anonet_current_username()));
create policy chat_pins_own_insert on public.chat_pins for insert to authenticated with check (username = (select public.anonet_current_username()));
create policy chat_pins_own_delete on public.chat_pins for delete to authenticated using (username = (select public.anonet_current_username()));
revoke all on public.chat_pins from anon, authenticated;
grant select, insert, delete on public.chat_pins to authenticated;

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
  return OLD;
end $f$;

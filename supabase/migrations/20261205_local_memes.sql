-- local.memes: мемы с картинкой, историей, смыслом и лором. Постить может любой вошедший пользователь.
create table if not exists public.memes(
 id uuid primary key default gen_random_uuid(),
 author_username text not null,
 author_avatar text not null default '',
 title text not null check (char_length(title) between 1 and 80),
 image text not null,
 origin text not null default '' check (char_length(origin) <= 3000),
 meaning text not null default '' check (char_length(meaning) <= 3000),
 lore text not null default '' check (char_length(lore) <= 3000),
 created_at timestamptz not null default now());
create index if not exists memes_created_idx on public.memes(created_at desc);
alter table public.memes enable row level security;
create policy memes_read on public.memes for select using (true);
create policy memes_insert_own on public.memes for insert to authenticated
 with check (author_username=(select public.anonet_current_username()) and (select public.anonet_can_write()));
create policy memes_delete_own_or_admin on public.memes for delete to authenticated
 using (author_username=(select public.anonet_current_username()) or (select public.anonet_is_admin()));
grant select on public.memes to anon;
grant select,insert,delete on public.memes to authenticated;
revoke truncate,trigger,references on public.memes from anon,authenticated;
create trigger anonet_moderation_memes before insert or update on public.memes
 for each row execute function private.anonet_enforce_moderation();
-- при удалении аккаунта удаляются и его мемы (функция private.anonet_cleanup_user_extras)

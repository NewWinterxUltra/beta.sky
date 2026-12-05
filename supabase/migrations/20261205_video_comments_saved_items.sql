-- Комментарии к видео и «Сохранённые» (посты и видео)
create table if not exists public.video_comments(
 id uuid primary key default gen_random_uuid(),
 video_id uuid not null references public.videos(id) on delete cascade,
 author_username text not null,
 author_avatar text not null default '',
 text text not null check (char_length(text) between 1 and 600),
 created_at timestamptz not null default now());
create index if not exists video_comments_video_idx on public.video_comments(video_id,created_at);
alter table public.video_comments enable row level security;
create policy video_comments_read on public.video_comments for select using (true);
create policy video_comments_insert_own on public.video_comments for insert to authenticated
 with check (author_username=(select public.anonet_current_username()));
create policy video_comments_delete on public.video_comments for delete to authenticated
 using (author_username=(select public.anonet_current_username())
  or exists(select 1 from public.videos v where v.id=video_comments.video_id and v.author_username=(select public.anonet_current_username())));
grant select on public.video_comments to anon;
grant select,insert,delete on public.video_comments to authenticated;
revoke truncate,trigger,references on public.video_comments from anon,authenticated;
create trigger anonet_moderation_video_comments before insert or update on public.video_comments
 for each row execute function private.anonet_enforce_moderation();

create table if not exists public.saved_items(
 username text not null,
 kind text not null check (kind in ('post','video')),
 item_id uuid not null,
 created_at timestamptz not null default now(),
 primary key(username,kind,item_id));
alter table public.saved_items enable row level security;
create policy saved_items_own_select on public.saved_items for select to authenticated using (username=(select public.anonet_current_username()));
create policy saved_items_own_insert on public.saved_items for insert to authenticated with check (username=(select public.anonet_current_username()));
create policy saved_items_own_delete on public.saved_items for delete to authenticated using (username=(select public.anonet_current_username()));
grant select,insert,delete on public.saved_items to authenticated;
revoke all on public.saved_items from anon;
revoke truncate,trigger,references on public.saved_items from authenticated;

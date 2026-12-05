-- Лайки, репосты, комментарии к мемам; мемы в «Сохранённых» (применено как memes_interactions_saved_memes).
alter table public.memes add column if not exists likes int not null default 0, add column if not exists reposts int not null default 0;
drop trigger if exists anonet_moderation_memes on public.memes;
create trigger anonet_moderation_memes before insert on public.memes for each row execute function private.anonet_enforce_moderation();
create table if not exists public.meme_likes(meme_id uuid not null references public.memes(id) on delete cascade, username text not null, created_at timestamptz not null default now(), primary key(meme_id,username));
create table if not exists public.meme_reposts(meme_id uuid not null references public.memes(id) on delete cascade, username text not null, created_at timestamptz not null default now(), primary key(meme_id,username));
create table if not exists public.meme_comments(id uuid primary key default gen_random_uuid(), meme_id uuid not null references public.memes(id) on delete cascade, author_username text not null, author_avatar text not null default '', text text not null check (char_length(text) between 1 and 600), created_at timestamptz not null default now());
create index if not exists meme_comments_idx on public.meme_comments(meme_id,created_at);
alter table public.meme_likes enable row level security; alter table public.meme_reposts enable row level security; alter table public.meme_comments enable row level security;
create policy meme_likes_read on public.meme_likes for select using (true);
create policy meme_likes_ins on public.meme_likes for insert to authenticated with check (username=(select public.anonet_current_username()));
create policy meme_likes_del on public.meme_likes for delete to authenticated using (username=(select public.anonet_current_username()));
create policy meme_reposts_read on public.meme_reposts for select using (true);
create policy meme_reposts_ins on public.meme_reposts for insert to authenticated with check (username=(select public.anonet_current_username()));
create policy meme_reposts_del on public.meme_reposts for delete to authenticated using (username=(select public.anonet_current_username()));
create policy meme_comments_read on public.meme_comments for select using (true);
create policy meme_comments_ins on public.meme_comments for insert to authenticated with check (author_username=(select public.anonet_current_username()) and (select public.anonet_can_write()));
create policy meme_comments_del on public.meme_comments for delete to authenticated using (author_username=(select public.anonet_current_username()) or (select public.anonet_is_admin()) or exists(select 1 from public.memes m where m.id=meme_comments.meme_id and m.author_username=(select public.anonet_current_username())));
grant select on public.meme_likes, public.meme_reposts, public.meme_comments to anon;
grant select,insert,delete on public.meme_likes, public.meme_reposts, public.meme_comments to authenticated;
revoke truncate,trigger,references on public.meme_likes, public.meme_reposts, public.meme_comments from anon,authenticated;
create trigger anonet_moderation_meme_comments before insert or update on public.meme_comments for each row execute function private.anonet_enforce_moderation();
create or replace function private.anonet_meme_counts() returns trigger language plpgsql security definer set search_path = '' as $f$
declare m uuid := coalesce(NEW.meme_id, OLD.meme_id);
begin
  update public.memes set likes=(select count(*) from public.meme_likes where meme_id=m), reposts=(select count(*) from public.meme_reposts where meme_id=m) where id=m;
  return null;
end $f$;
revoke all on function private.anonet_meme_counts() from public, anon, authenticated;
create trigger anonet_meme_likes_count after insert or delete on public.meme_likes for each row execute function private.anonet_meme_counts();
create trigger anonet_meme_reposts_count after insert or delete on public.meme_reposts for each row execute function private.anonet_meme_counts();
alter table public.saved_items drop constraint if exists saved_items_kind_check;
alter table public.saved_items add constraint saved_items_kind_check check (kind in ('post','video','meme'));
create trigger anonet_cleanup_saved_meme after delete on public.memes for each row execute function private.anonet_cleanup_saved_item('meme');
-- private.anonet_cleanup_user_extras дополнен удалением мемов, лайков, репостов и комментариев к мемам пользователя.

alter table public.memes add column if not exists tag text not null default '' check (tag in ('', 'лор', 'кринж', 'классика'));
create index if not exists memes_tag_idx on public.memes(tag);
create index if not exists memes_created_idx on public.memes(created_at desc);

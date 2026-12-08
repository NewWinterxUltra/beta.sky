-- News tab: BBC News Russian RSS is fetched inside the database every 30 minutes.
-- No public endpoint: fetch_bbc_news() is executable only by the cron job (postgres).
create extension if not exists http with schema extensions;
create extension if not exists pg_cron;

create table if not exists public.news_items (
  id bigint generated always as identity primary key,
  source text not null default 'BBC News Русская служба',
  title text not null,
  summary text,
  link text not null unique,
  published_at timestamptz not null default now(),
  fetched_at timestamptz not null default now()
);
create index if not exists news_items_published_idx on public.news_items (published_at desc);

alter table public.news_items enable row level security;
drop policy if exists news_items_read on public.news_items;
create policy news_items_read on public.news_items for select to anon, authenticated using (true);
grant select on public.news_items to anon, authenticated;
revoke insert, update, delete, truncate on public.news_items from anon, authenticated;

create or replace function public.try_parse_ts(t text)
returns timestamptz
language plpgsql
immutable
set search_path = ''
as $$
begin
  return t::timestamptz;
exception when others then
  return null;
end;
$$;

create or replace function public.fetch_bbc_news()
returns integer
language plpgsql
security definer
set search_path = ''
as $$
declare
  resp record;
  doc xml;
  n integer := 0;
begin
  perform extensions.http_set_curlopt('CURLOPT_TIMEOUT', '20');
  select * into resp from extensions.http_get('https://feeds.bbci.co.uk/russian/rss.xml');
  if resp.status <> 200 then
    raise warning 'fetch_bbc_news: HTTP %', resp.status;
    return 0;
  end if;
  doc := xmlparse(document regexp_replace(resp.content, '^\s*<\?xml[^>]*\?>', ''));

  with items as (
    select x.title, x.summary, x.link, x.pub
    from xmltable('/rss/channel/item' passing doc columns
      title text path 'title',
      summary text path 'description',
      link text path 'link',
      pub text path 'pubDate') x
    where x.title is not null and x.link is not null
  ), ins as (
    insert into public.news_items (title, summary, link, published_at)
    select left(btrim(title), 500), left(btrim(summary), 2000), btrim(link),
           coalesce(public.try_parse_ts(pub), now())
    from items
    on conflict (link) do nothing
    returning 1
  )
  select count(*) into n from ins;

  delete from public.news_items where published_at < now() - interval '7 days';
  return n;
end;
$$;

revoke execute on function public.fetch_bbc_news() from public, anon, authenticated;
revoke execute on function public.try_parse_ts(text) from public, anon, authenticated;

select cron.unschedule('fetch-bbc-news') where exists (select 1 from cron.job where jobname = 'fetch-bbc-news');
select cron.schedule('fetch-bbc-news', '*/30 * * * *', $$select public.fetch_bbc_news()$$);

create or replace function public.anonet_trending_tags() returns table(tag text, n bigint)
language sql stable security invoker set search_path = '' as $f$
  select lower(m[1]) as tag, count(*) as n
  from public.posts p, regexp_matches(p.content, '#([\w]{2,30})', 'g') as m
  where p.created_at > now() - interval '7 days' and m[1] !~ '^\d+$'
  group by 1 order by 2 desc, 1 limit 10
$f$;
revoke all on function public.anonet_trending_tags() from public;
grant execute on function public.anonet_trending_tags() to anon, authenticated;

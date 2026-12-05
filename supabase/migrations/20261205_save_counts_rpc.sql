-- Публичный счётчик сохранений: возвращает только числа, не кто сохранил (применено как save_counts_rpc).
create or replace function public.anonet_save_counts(p_kind text, p_ids uuid[])
returns table(item_id uuid, n bigint)
language sql stable security definer set search_path = ''
as $f$
  select s.item_id, count(*)::bigint
    from public.saved_items s
   where s.kind = p_kind and s.item_id = any(p_ids[1:200])
   group by s.item_id
$f$;
revoke all on function public.anonet_save_counts(text, uuid[]) from public;
grant execute on function public.anonet_save_counts(text, uuid[]) to anon, authenticated;

-- Подарки: сначала покупаешь (лежат у тебя), потом даришь
create table if not exists public.sky_gift_stock (
  id bigint generated always as identity primary key,
  owner text not null,
  item_code text not null references public.sky_items(code),
  price numeric(12,2) not null,
  created_at timestamptz not null default now(),
  given_gift bigint references public.sky_gifts(id),
  given_at timestamptz
);
create index if not exists sky_gift_stock_owner_idx on public.sky_gift_stock (owner) where given_gift is null;
alter table public.sky_gift_stock enable row level security;
revoke all on public.sky_gift_stock from anon, authenticated;

create or replace function public.sky_buy_gift(p_wallet uuid, p_item text) returns json
language plpgsql security definer set search_path = '' as $$
declare me text := public.anonet_current_username(); it record; sid bigint;
begin
  if me is null then raise exception 'Войди в аккаунт'; end if;
  select * into it from public.sky_items where code = p_item and kind = 'gift' and active;
  if it.code is null then raise exception 'Такого подарка нет'; end if;
  insert into public.sky_gift_stock (owner, item_code, price) values (me, it.code, it.price) returning id into sid;
  perform public.sky_charge(p_wallet, it.price, 'gift', 'stock:' || sid, 'Покупка подарка «' || it.name || '»');
  return json_build_object('ok', true, 'id', sid, 'balance', public.sky_wallet_balance(p_wallet));
end; $$;

create or replace function public.sky_my_gift_stock() returns json
language plpgsql stable security definer set search_path = '' as $$
declare me text := public.anonet_current_username();
begin
  if me is null then return '[]'::json; end if;
  return coalesce((select json_agg(json_build_object('id', s.id, 'item', s.item_code, 'name', i.name, 'emoji', i.data->>'emoji', 'price', s.price, 'created_at', s.created_at) order by s.created_at)
    from public.sky_gift_stock s join public.sky_items i on i.code = s.item_code
    where s.owner = me and s.given_gift is null), '[]'::json);
end; $$;

create or replace function public.sky_give_gift(p_stock bigint, p_to text, p_message text default null, p_anonymous boolean default false) returns json
language plpgsql security definer set search_path = '' as $$
declare me text := public.anonet_current_username(); s record; target text; gid bigint;
begin
  if me is null then raise exception 'Войди в аккаунт'; end if;
  select * into s from public.sky_gift_stock where id = p_stock and owner = me for update;
  if s.id is null then raise exception 'Этого подарка у тебя нет'; end if;
  if s.given_gift is not null then raise exception 'Этот подарок уже подарен'; end if;
  select username into target from public.users where username = regexp_replace(btrim(coalesce(p_to, '')), '^@', '');
  if target is null then raise exception 'Пользователь не найден'; end if;
  if target = me then raise exception 'Нельзя подарить подарок самому себе'; end if;
  insert into public.sky_gifts (item_code, from_user, to_user, message, anonymous, price)
  values (s.item_code, me, target, nullif(left(btrim(coalesce(p_message, '')), 120), ''), coalesce(p_anonymous, false), s.price) returning id into gid;
  update public.sky_gift_stock set given_gift = gid, given_at = now() where id = s.id;
  return json_build_object('ok', true, 'id', gid, 'to', target);
end; $$;

-- дарить можно только купленное заранее
revoke execute on function public.sky_send_gift(uuid, text, text, text, boolean) from authenticated, anon, public;
revoke execute on function public.sky_buy_gift(uuid, text), public.sky_my_gift_stock(), public.sky_give_gift(bigint, text, text, boolean) from public, anon;
grant execute on function public.sky_buy_gift(uuid, text), public.sky_my_gift_stock(), public.sky_give_gift(bigint, text, text, boolean) to authenticated;

-- SkyToken: кошельки (до 2 на человека), переводы между кошельками, история.
-- Награды (sky_awards) идут на основной кошелёк владельца.

create table if not exists public.sky_wallets (
  id uuid primary key default gen_random_uuid(),
  owner text not null,
  name text not null default 'Основной' check (char_length(name) between 1 and 24),
  code text not null unique,
  is_main boolean not null default false,
  created_at timestamptz not null default now()
);
create unique index if not exists sky_wallets_one_main on public.sky_wallets (owner) where is_main;
create index if not exists sky_wallets_owner_idx on public.sky_wallets (owner);
alter table public.sky_wallets enable row level security;
drop policy if exists sky_wallets_own on public.sky_wallets;
create policy sky_wallets_own on public.sky_wallets for select to authenticated using (owner = public.anonet_current_username());
grant select on public.sky_wallets to authenticated;
revoke insert, update, delete, truncate on public.sky_wallets from anon, authenticated;

-- переводы теперь между кошельками (таблица ещё пустая)
alter table public.sky_transfers add column if not exists from_wallet uuid references public.sky_wallets(id);
alter table public.sky_transfers add column if not exists to_wallet uuid references public.sky_wallets(id);
alter table public.sky_transfers alter column from_wallet set not null;
alter table public.sky_transfers alter column to_wallet set not null;
alter table public.sky_transfers drop constraint if exists sky_transfers_check;
alter table public.sky_transfers add constraint sky_transfers_diff_wallet check (from_wallet <> to_wallet);
create index if not exists sky_transfers_fw on public.sky_transfers (from_wallet, created_at desc);
create index if not exists sky_transfers_tw on public.sky_transfers (to_wallet, created_at desc);

create or replace function public.sky_new_code() returns text language plpgsql volatile security definer set search_path = '' as $$
declare a text := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789'; b bytea; c text; i int;
begin
  loop
    b := extensions.gen_random_bytes(20); c := 'FSKY';
    for i in 0..19 loop c := c || substr(a, (get_byte(b, i) % 32) + 1, 1); end loop;
    exit when not exists (select 1 from public.sky_wallets where code = c);
  end loop;
  return c;
end; $$;

create or replace function public.sky_ensure_main(p_owner text) returns uuid language plpgsql security definer set search_path = '' as $$
declare w uuid;
begin
  if p_owner is null then return null; end if;
  select id into w from public.sky_wallets where owner = p_owner and is_main;
  if w is null then
    insert into public.sky_wallets (owner, name, code, is_main) values (p_owner, 'Основной', public.sky_new_code(), true)
    on conflict do nothing returning id into w;
    if w is null then select id into w from public.sky_wallets where owner = p_owner and is_main; end if;
  end if;
  return w;
end; $$;

select public.sky_ensure_main(username) from public.users;

create or replace function public.sky_on_user() returns trigger language plpgsql security definer set search_path = '' as $$
begin
  begin perform public.sky_ensure_main(new.username); exception when others then null; end;
  return new;
end; $$;
drop trigger if exists sky_users on public.users;
create trigger sky_users after insert on public.users for each row execute function public.sky_on_user();

create or replace function public.sky_wallet_balance(p_wallet uuid) returns numeric language sql stable security definer set search_path = '' as $$
  select coalesce((select sum(a.amount) from public.sky_awards a join public.sky_wallets w on w.owner = a.username and w.is_main where w.id = p_wallet), 0)
       + coalesce((select sum(amount) from public.sky_transfers where to_wallet = p_wallet), 0)
       - coalesce((select sum(amount) from public.sky_transfers where from_wallet = p_wallet), 0);
$$;
create or replace function public.sky_wallet_week(p_wallet uuid) returns numeric language sql stable security definer set search_path = '' as $$
  select coalesce((select sum(a.amount) from public.sky_awards a join public.sky_wallets w on w.owner = a.username and w.is_main
                   where w.id = p_wallet and a.created_at > now() - interval '7 days'), 0)
       + coalesce((select sum(amount) from public.sky_transfers where to_wallet = p_wallet and created_at > now() - interval '7 days'), 0);
$$;

create or replace function public.sky_balance(p_username text) returns numeric language sql stable security definer set search_path = '' as $$
  select public.sky_wallet_balance(id) from public.sky_wallets where owner = p_username and is_main;
$$;

-- публично: основной кошелёк человека (для профиля и значка)
create or replace function public.sky_wallet(p_username text) returns json language plpgsql stable security definer set search_path = '' as $$
declare w record;
begin
  select * into w from public.sky_wallets where owner = p_username and is_main;
  if w.id is null then return json_build_object('username', p_username, 'balance', 0, 'week', 0, 'code', null); end if;
  return json_build_object('username', p_username, 'balance', public.sky_wallet_balance(w.id), 'week', public.sky_wallet_week(w.id),
                           'code', w.code, 'name', w.name, 'count', (select count(*) from public.sky_awards where username = p_username));
end; $$;

-- мои кошельки
create or replace function public.sky_my_wallets() returns json language plpgsql security definer set search_path = '' as $$
declare me text := public.anonet_current_username();
begin
  if me is null then raise exception 'Войди в аккаунт'; end if;
  perform public.sky_ensure_main(me);
  return coalesce((select json_agg(json_build_object('id', id, 'name', name, 'code', code, 'is_main', is_main,
           'balance', public.sky_wallet_balance(id), 'week', public.sky_wallet_week(id)) order by is_main desc, created_at)
         from public.sky_wallets where owner = me), '[]'::json);
end; $$;

create or replace function public.sky_open_wallet(p_name text default null) returns json language plpgsql security definer set search_path = '' as $$
declare me text := public.anonet_current_username(); n int; nm text; w record;
begin
  if me is null then raise exception 'Войди в аккаунт'; end if;
  perform public.sky_ensure_main(me);
  perform pg_advisory_xact_lock(hashtext('skyw:' || me));
  select count(*) into n from public.sky_wallets where owner = me;
  if n >= 2 then raise exception 'Можно открыть не больше двух кошельков'; end if;
  nm := nullif(left(btrim(coalesce(p_name, '')), 24), '');
  insert into public.sky_wallets (owner, name, code, is_main) values (me, coalesce(nm, 'Копилка'), public.sky_new_code(), false) returning * into w;
  return json_build_object('id', w.id, 'name', w.name, 'code', w.code, 'is_main', false, 'balance', 0, 'week', 0);
end; $$;

-- кому переводим: ник или номер кошелька (пробелы и регистр не важны)
create or replace function public.sky_resolve(p_to text) returns json language plpgsql stable security definer set search_path = '' as $$
declare t text := btrim(coalesce(p_to, '')); w record;
begin
  t := regexp_replace(t, '^@', '');
  if upper(replace(t, ' ', '')) ~ '^FSKY[A-Z0-9]{20}$' then
    select * into w from public.sky_wallets where code = upper(replace(t, ' ', ''));
  else
    select sw.* into w from public.sky_wallets sw join public.users u on u.username = sw.owner where lower(u.username) = lower(t) and sw.is_main limit 1;
  end if;
  if w.id is null then return null; end if;
  return json_build_object('owner', w.owner, 'name', w.name, 'code', w.code, 'is_main', w.is_main);
end; $$;

drop function if exists public.sky_transfer(text, numeric, text);
create or replace function public.sky_transfer(p_from uuid, p_to text, p_amount numeric, p_note text default null)
returns json language plpgsql security definer set search_path = '' as $$
declare me text := public.anonet_current_username(); amt numeric(12,2); bal numeric; src record; dst record; t text;
begin
  if me is null then raise exception 'Войди в аккаунт, чтобы переводить SkyToken'; end if;
  select * into src from public.sky_wallets where id = p_from and owner = me;
  if src.id is null then raise exception 'Это не твой кошелёк'; end if;
  amt := round(coalesce(p_amount, 0), 2);
  if amt < 0.01 then raise exception 'Минимальный перевод — 0,01 SkyToken'; end if;
  if amt > 1000000 then raise exception 'Слишком большая сумма'; end if;
  t := regexp_replace(btrim(coalesce(p_to, '')), '^@', '');
  if upper(replace(t, ' ', '')) ~ '^FSKY[A-Z0-9]{20}$' then
    select * into dst from public.sky_wallets where code = upper(replace(t, ' ', ''));
  else
    select * into dst from public.sky_wallets where id = public.sky_ensure_main((select username from public.users where lower(username) = lower(t) limit 1));
  end if;
  if dst.id is null then raise exception 'Получатель не найден: проверь ник или номер кошелька'; end if;
  if dst.id = src.id then raise exception 'Нельзя перевести на тот же кошелёк'; end if;
  perform pg_advisory_xact_lock(hashtext('skyt:' || src.id::text));
  bal := public.sky_wallet_balance(src.id);
  if bal < amt then raise exception 'Недостаточно SkyToken: в кошельке %', replace(to_char(bal, 'FM999999990.00'), '.', ','); end if;
  insert into public.sky_transfers (from_user, to_user, from_wallet, to_wallet, amount, note)
  values (me, dst.owner, src.id, dst.id, amt, nullif(left(btrim(coalesce(p_note, '')), 80), ''));
  return json_build_object('ok', true, 'balance', public.sky_wallet_balance(src.id), 'to', dst.owner, 'to_name', dst.name, 'amount', amt);
end; $$;

-- история своего кошелька
create or replace function public.sky_history(p_wallet uuid) returns json language plpgsql stable security definer set search_path = '' as $$
declare me text := public.anonet_current_username(); w record;
begin
  select * into w from public.sky_wallets where id = p_wallet and owner = me;
  if w.id is null then raise exception 'Это не твой кошелёк'; end if;
  return coalesce((select json_agg(x order by x.created_at desc) from (
    (select 'award' t, kind, note, amount, created_at, null::text who from public.sky_awards where w.is_main and username = w.owner order by created_at desc limit 80)
    union all
    (select 'in', 'in', note, amount, created_at,
       case when from_user = me then 'self:' || (select name from public.sky_wallets where id = from_wallet) else from_user end
     from public.sky_transfers where to_wallet = w.id order by created_at desc limit 80)
    union all
    (select 'out', 'out', note, -amount, created_at,
       case when to_user = me then 'self:' || (select name from public.sky_wallets where id = to_wallet) else to_user end
     from public.sky_transfers where from_wallet = w.id order by created_at desc limit 80)
  ) x), '[]'::json);
end; $$;

revoke execute on function public.sky_new_code(), public.sky_ensure_main(text), public.sky_on_user(), public.sky_wallet_balance(uuid),
  public.sky_wallet_week(uuid), public.sky_balance(text) from public, anon, authenticated;
grant execute on function public.sky_wallet(text), public.sky_resolve(text) to anon, authenticated;
revoke execute on function public.sky_my_wallets(), public.sky_open_wallet(text), public.sky_transfer(uuid, text, numeric, text), public.sky_history(uuid) from public, anon;
grant execute on function public.sky_my_wallets(), public.sky_open_wallet(text), public.sky_transfer(uuid, text, numeric, text), public.sky_history(uuid) to authenticated;

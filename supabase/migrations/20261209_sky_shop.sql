-- SkyToken: магазин (оформление, продвижение, особые реакции), подарки, розыгрыши.
-- Все списания — в sky_spend; баланс кошелька = награды + входящие − исходящие − траты.

create table if not exists public.sky_items (
  code text primary key,
  kind text not null check (kind in ('frame','color','badge','reactions','boost','gift')),
  name text not null,
  price numeric(12,2) not null check (price > 0),
  data jsonb not null default '{}'::jsonb,
  sort int not null default 0,
  active boolean not null default true
);
alter table public.sky_items enable row level security;
drop policy if exists sky_items_read on public.sky_items;
create policy sky_items_read on public.sky_items for select to anon, authenticated using (active);
grant select on public.sky_items to anon, authenticated;
revoke insert, update, delete, truncate on public.sky_items from anon, authenticated;

insert into public.sky_items (code, kind, name, price, data, sort) values
 ('frame_gold','frame','Золото',15,'{"emoji":"🥇"}',10),
 ('frame_ice','frame','Лёд',15,'{"emoji":"❄️"}',11),
 ('frame_fire','frame','Огонь',20,'{"emoji":"🔥"}',12),
 ('frame_neon','frame','Неон',25,'{"emoji":"🌈"}',13),
 ('frame_space','frame','Космос',30,'{"emoji":"🌌"}',14),
 ('color_blue','color','Небесный',8,'{}',20),
 ('color_pink','color','Розовый',8,'{}',21),
 ('color_emerald','color','Изумруд',8,'{}',22),
 ('color_gold','color','Золотой',10,'{}',23),
 ('color_rainbow','color','Радуга',20,'{}',24),
 ('badge_star','badge','Звезда',5,'{"emoji":"⭐"}',30),
 ('badge_fire','badge','Огонёк',5,'{"emoji":"🔥"}',31),
 ('badge_clover','badge','Клевер',5,'{"emoji":"🍀"}',32),
 ('badge_rocket','badge','Ракета',8,'{"emoji":"🚀"}',33),
 ('badge_diamond','badge','Алмаз',12,'{"emoji":"💎"}',34),
 ('badge_crown','badge','Корона',15,'{"emoji":"👑"}',35),
 ('reactions_pack','reactions','Особые реакции',15,'{"emojis":["💎","🚀","👑","🦄","🍾","🤯","😎","💯","🌈","⚡"]}',40),
 ('boost_24','boost','Поднять пост на 24 часа',10,'{"hours":24}',50),
 ('gift_heart','gift','Сердечко',2,'{"emoji":"💝"}',60),
 ('gift_rose','gift','Роза',3,'{"emoji":"🌹"}',61),
 ('gift_teddy','gift','Мишка',5,'{"emoji":"🧸"}',62),
 ('gift_cake','gift','Торт',8,'{"emoji":"🎂"}',63),
 ('gift_cup','gift','Кубок',12,'{"emoji":"🏆"}',64),
 ('gift_diamond','gift','Алмаз',20,'{"emoji":"💎"}',65),
 ('gift_rocket','gift','Ракета',30,'{"emoji":"🚀"}',66),
 ('gift_crown','gift','Корона',50,'{"emoji":"👑"}',67)
on conflict (code) do update set kind = excluded.kind, name = excluded.name, price = excluded.price, data = excluded.data, sort = excluded.sort, active = true;

-- траты
create table if not exists public.sky_spend (
  id bigint generated always as identity primary key,
  wallet_id uuid not null references public.sky_wallets(id),
  username text not null,
  amount numeric(12,2) not null check (amount > 0),
  kind text not null,
  ref text,
  note text,
  created_at timestamptz not null default now()
);
create index if not exists sky_spend_wallet_idx on public.sky_spend (wallet_id, created_at desc);
alter table public.sky_spend enable row level security;
revoke all on public.sky_spend from anon, authenticated;

-- купленное и выбранное оформление (видно всем — его показывают на сайте)
create table if not exists public.sky_owned (
  username text not null,
  item_code text not null references public.sky_items(code),
  created_at timestamptz not null default now(),
  primary key (username, item_code)
);
alter table public.sky_owned enable row level security;
drop policy if exists sky_owned_read on public.sky_owned;
create policy sky_owned_read on public.sky_owned for select to anon, authenticated using (true);
grant select on public.sky_owned to anon, authenticated;
revoke insert, update, delete, truncate on public.sky_owned from anon, authenticated;

create table if not exists public.sky_style (
  username text primary key,
  frame text references public.sky_items(code),
  color text references public.sky_items(code),
  badge text references public.sky_items(code),
  updated_at timestamptz not null default now()
);
alter table public.sky_style enable row level security;
drop policy if exists sky_style_read on public.sky_style;
create policy sky_style_read on public.sky_style for select to anon, authenticated using (true);
grant select on public.sky_style to anon, authenticated;
revoke insert, update, delete, truncate on public.sky_style from anon, authenticated;

-- продвижение постов
create table if not exists public.sky_boosts (
  post_id uuid primary key,
  username text not null,
  until timestamptz not null
);
alter table public.sky_boosts enable row level security;
drop policy if exists sky_boosts_read on public.sky_boosts;
create policy sky_boosts_read on public.sky_boosts for select to anon, authenticated using (until > now());
grant select on public.sky_boosts to anon, authenticated;
revoke insert, update, delete, truncate on public.sky_boosts from anon, authenticated;

-- подарки (читаются только через функцию: скрывает анонимного отправителя)
create table if not exists public.sky_gifts (
  id bigint generated always as identity primary key,
  item_code text not null references public.sky_items(code),
  from_user text not null,
  to_user text not null,
  message text check (message is null or char_length(message) <= 120),
  anonymous boolean not null default false,
  price numeric(12,2) not null,
  sold boolean not null default false,
  created_at timestamptz not null default now(),
  check (from_user <> to_user)
);
create index if not exists sky_gifts_to_idx on public.sky_gifts (to_user, created_at desc);
alter table public.sky_gifts enable row level security;
revoke all on public.sky_gifts from anon, authenticated;

-- розыгрыши
create table if not exists public.sky_giveaways (
  id bigint generated always as identity primary key,
  creator text not null,
  wallet_id uuid not null references public.sky_wallets(id),
  title text not null check (char_length(title) between 1 and 80),
  prize numeric(12,2) not null check (prize >= 1),
  winners int not null check (winners between 1 and 10),
  ends_at timestamptz not null,
  status text not null default 'active' check (status in ('active','done')),
  result jsonb,
  created_at timestamptz not null default now()
);
create table if not exists public.sky_giveaway_entries (
  giveaway_id bigint not null references public.sky_giveaways(id) on delete cascade,
  username text not null,
  created_at timestamptz not null default now(),
  primary key (giveaway_id, username)
);
alter table public.sky_giveaways enable row level security;
alter table public.sky_giveaway_entries enable row level security;
revoke all on public.sky_giveaways, public.sky_giveaway_entries from anon, authenticated;

-- ===== баланс и история с учётом трат =====
create or replace function public.sky_wallet_balance(p_wallet uuid) returns numeric language sql stable security definer set search_path = '' as $$
  select coalesce((select sum(a.amount) from public.sky_awards a join public.sky_wallets w on w.owner = a.username and w.is_main where w.id = p_wallet), 0)
       + coalesce((select sum(amount) from public.sky_transfers where to_wallet = p_wallet), 0)
       - coalesce((select sum(amount) from public.sky_transfers where from_wallet = p_wallet), 0)
       - coalesce((select sum(amount) from public.sky_spend where wallet_id = p_wallet), 0);
$$;

create or replace function public.sky_history(p_wallet uuid) returns json language plpgsql stable security definer set search_path = '' as $$
declare me text := public.anonet_current_username(); w record;
begin
  select * into w from public.sky_wallets where id = p_wallet and owner = me;
  if w.id is null then raise exception 'Это не твой кошелёк'; end if;
  return coalesce((select json_agg(x order by x.created_at desc) from (
    (select 'award' t, kind, note, amount, created_at, null::text who, null::bigint tx, null::text code from public.sky_awards where w.is_main and username = w.owner order by created_at desc limit 80)
    union all
    (select 'in', 'in', s.note, s.amount, s.created_at,
       case when s.from_user = me then 'self:' || fw.name else s.from_user end, s.id, fw.code
     from public.sky_transfers s join public.sky_wallets fw on fw.id = s.from_wallet where s.to_wallet = w.id order by s.created_at desc limit 80)
    union all
    (select 'out', 'out', s.note, -s.amount, s.created_at,
       case when s.to_user = me then 'self:' || tw.name else s.to_user end, s.id, tw.code
     from public.sky_transfers s join public.sky_wallets tw on tw.id = s.to_wallet where s.from_wallet = w.id order by s.created_at desc limit 80)
    union all
    (select 'spend', kind, note, -amount, created_at, null, id, null from public.sky_spend where wallet_id = w.id order by created_at desc limit 80)
  ) x), '[]'::json);
end; $$;

-- списание с кошелька (только своего, только если хватает)
create or replace function public.sky_charge(p_wallet uuid, p_amount numeric, p_kind text, p_ref text, p_note text) returns bigint
language plpgsql security definer set search_path = '' as $$
declare me text := public.anonet_current_username(); w record; bal numeric; sid bigint;
begin
  if me is null then raise exception 'Войди в аккаунт'; end if;
  select * into w from public.sky_wallets where id = p_wallet and owner = me;
  if w.id is null then raise exception 'Это не твой кошелёк'; end if;
  perform pg_advisory_xact_lock(hashtext('skyt:' || w.id::text));
  bal := public.sky_wallet_balance(w.id);
  if bal < p_amount then raise exception 'Недостаточно SkyToken: нужно %, в кошельке %', replace(to_char(p_amount, 'FM999999990.00'), '.', ','), replace(to_char(bal, 'FM999999990.00'), '.', ','); end if;
  insert into public.sky_spend (wallet_id, username, amount, kind, ref, note) values (w.id, me, p_amount, p_kind, p_ref, p_note) returning id into sid;
  return sid;
end; $$;

-- ===== магазин =====
create or replace function public.sky_buy(p_wallet uuid, p_item text) returns json language plpgsql security definer set search_path = '' as $$
declare me text := public.anonet_current_username(); it record;
begin
  if me is null then raise exception 'Войди в аккаунт'; end if;
  select * into it from public.sky_items where code = p_item and active;
  if it.code is null or it.kind not in ('frame','color','badge','reactions') then raise exception 'Такого товара нет'; end if;
  if exists (select 1 from public.sky_owned where username = me and item_code = it.code) then raise exception 'Уже куплено'; end if;
  perform public.sky_charge(p_wallet, it.price, 'shop', it.code, 'Магазин: ' || it.name);
  insert into public.sky_owned (username, item_code) values (me, it.code);
  if it.kind in ('frame','color','badge') then
    insert into public.sky_style (username) values (me) on conflict do nothing;
    execute format('update public.sky_style set %I = $1, updated_at = now() where username = $2', it.kind) using it.code, me;
  end if;
  return json_build_object('ok', true, 'item', it.code, 'balance', public.sky_wallet_balance(p_wallet));
end; $$;

create or replace function public.sky_equip(p_kind text, p_item text) returns json language plpgsql security definer set search_path = '' as $$
declare me text := public.anonet_current_username();
begin
  if me is null then raise exception 'Войди в аккаунт'; end if;
  if p_kind not in ('frame','color','badge') then raise exception 'Неизвестный тип'; end if;
  if p_item is not null and not exists (select 1 from public.sky_owned o join public.sky_items i on i.code = o.item_code
       where o.username = me and o.item_code = p_item and i.kind = p_kind) then raise exception 'Сначала купи это в магазине'; end if;
  insert into public.sky_style (username) values (me) on conflict do nothing;
  execute format('update public.sky_style set %I = $1, updated_at = now() where username = $2', p_kind) using p_item, me;
  return json_build_object('ok', true);
end; $$;

create or replace function public.sky_boost(p_wallet uuid, p_post uuid) returns json language plpgsql security definer set search_path = '' as $$
declare me text := public.anonet_current_username(); it record; u timestamptz;
begin
  if me is null then raise exception 'Войди в аккаунт'; end if;
  if not exists (select 1 from public.posts where id = p_post and author_username = me) then raise exception 'Поднимать можно только свои посты'; end if;
  select * into it from public.sky_items where code = 'boost_24' and active;
  perform public.sky_charge(p_wallet, it.price, 'boost', p_post::text, 'Поднятие поста на 24 часа');
  insert into public.sky_boosts (post_id, username, until) values (p_post, me, now() + interval '24 hours')
  on conflict (post_id) do update set until = greatest(public.sky_boosts.until, now()) + interval '24 hours'
  returning until into u;
  return json_build_object('ok', true, 'until', u, 'balance', public.sky_wallet_balance(p_wallet));
end; $$;

-- особые реакции: сервер не даёт поставить их без покупки набора
create or replace function public.sky_check_reaction() returns trigger language plpgsql security definer set search_path = '' as $$
declare em jsonb;
begin
  select data->'emojis' into em from public.sky_items where code = 'reactions_pack';
  if em is not null and em ? new.emoji and not exists (select 1 from public.sky_owned where username = new.user_name and item_code = 'reactions_pack') then
    raise exception 'Особые реакции доступны после покупки набора в магазине SkyToken';
  end if;
  return new;
end; $$;
drop trigger if exists sky_reaction_guard on public.chat_message_reactions;
create trigger sky_reaction_guard before insert on public.chat_message_reactions for each row execute function public.sky_check_reaction();

-- ===== подарки =====
create or replace function public.sky_send_gift(p_wallet uuid, p_to text, p_item text, p_message text default null, p_anonymous boolean default false)
returns json language plpgsql security definer set search_path = '' as $$
declare me text := public.anonet_current_username(); it record; target text; gid bigint;
begin
  if me is null then raise exception 'Войди в аккаунт'; end if;
  select * into it from public.sky_items where code = p_item and kind = 'gift' and active;
  if it.code is null then raise exception 'Такого подарка нет'; end if;
  select username into target from public.users where username = regexp_replace(btrim(coalesce(p_to, '')), '^@', '');
  if target is null then raise exception 'Пользователь не найден'; end if;
  if target = me then raise exception 'Нельзя подарить подарок самому себе'; end if;
  insert into public.sky_gifts (item_code, from_user, to_user, message, anonymous, price)
  values (it.code, me, target, nullif(left(btrim(coalesce(p_message, '')), 120), ''), coalesce(p_anonymous, false), it.price) returning id into gid;
  perform public.sky_charge(p_wallet, it.price, 'gift', gid::text, 'Подарок «' || it.name || '» для @' || target);
  return json_build_object('ok', true, 'id', gid, 'balance', public.sky_wallet_balance(p_wallet));
end; $$;

create or replace function public.sky_user_gifts(p_username text) returns json language plpgsql stable security definer set search_path = '' as $$
declare me text := public.anonet_current_username();
begin
  return coalesce((select json_agg(json_build_object(
      'id', g.id, 'item', g.item_code, 'name', i.name, 'emoji', i.data->>'emoji', 'price', g.price,
      'from', case when not g.anonymous or me = g.to_user or me = g.from_user then g.from_user end,
      'anonymous', g.anonymous, 'message', g.message, 'created_at', g.created_at,
      'sell', case when me = g.to_user then round(g.price * 0.8, 2) end) order by g.created_at desc)
    from public.sky_gifts g join public.sky_items i on i.code = g.item_code
    where g.to_user = p_username and not g.sold), '[]'::json);
end; $$;

create or replace function public.sky_sell_gift(p_gift bigint) returns json language plpgsql security definer set search_path = '' as $$
declare me text := public.anonet_current_username(); g record; v numeric;
begin
  if me is null then raise exception 'Войди в аккаунт'; end if;
  select * into g from public.sky_gifts where id = p_gift and to_user = me for update;
  if g.id is null then raise exception 'Это не твой подарок'; end if;
  if g.sold then raise exception 'Подарок уже обменян'; end if;
  v := round(g.price * 0.8, 2);
  update public.sky_gifts set sold = true where id = g.id;
  perform public.sky_ensure_main(me);
  perform public.sky_award(me, 'gift_sold', 'gs:' || g.id, v, 'Обмен подарка на SkyToken');
  return json_build_object('ok', true, 'amount', v);
end; $$;

-- ===== розыгрыши =====
create or replace function public.sky_giveaway_create(p_wallet uuid, p_title text, p_prize numeric, p_winners int, p_hours int)
returns json language plpgsql security definer set search_path = '' as $$
declare me text := public.anonet_current_username(); pr numeric(12,2) := round(coalesce(p_prize, 0), 2); gid bigint;
begin
  if me is null then raise exception 'Войди в аккаунт'; end if;
  if pr < 1 then raise exception 'Призовой фонд — минимум 1 SkyToken'; end if;
  if coalesce(p_winners, 0) not between 1 and 10 then raise exception 'Победителей — от 1 до 10'; end if;
  if pr / p_winners < 0.01 then raise exception 'Слишком маленький приз на одного победителя'; end if;
  if coalesce(p_hours, 0) not in (1, 6, 24, 72, 168) then raise exception 'Выбери длительность розыгрыша'; end if;
  if char_length(btrim(coalesce(p_title, ''))) < 1 then raise exception 'Придумай название розыгрыша'; end if;
  insert into public.sky_giveaways (creator, wallet_id, title, prize, winners, ends_at)
  values (me, p_wallet, left(btrim(p_title), 80), pr, p_winners, now() + make_interval(hours => p_hours)) returning id into gid;
  perform public.sky_charge(p_wallet, pr, 'giveaway', gid::text, 'Призовой фонд розыгрыша');
  return json_build_object('ok', true, 'id', gid);
end; $$;

create or replace function public.sky_giveaway_join(p_id bigint) returns json language plpgsql security definer set search_path = '' as $$
declare me text := public.anonet_current_username(); g record;
begin
  if me is null then raise exception 'Войди в аккаунт'; end if;
  select * into g from public.sky_giveaways where id = p_id;
  if g.id is null then raise exception 'Розыгрыш не найден'; end if;
  if g.status <> 'active' or g.ends_at <= now() then raise exception 'Розыгрыш уже закончился'; end if;
  if g.creator = me then raise exception 'В своём розыгрыше участвовать нельзя'; end if;
  insert into public.sky_giveaway_entries (giveaway_id, username) values (p_id, me) on conflict do nothing;
  return json_build_object('ok', true);
end; $$;

create or replace function public.sky_giveaways_list() returns json language sql stable security definer set search_path = '' as $$
  select coalesce(json_agg(x order by x.active desc, x.ends_at desc), '[]'::json) from (
    select g.id, g.creator, g.title, g.prize, g.winners, g.ends_at, g.status, g.result, (g.status = 'active') active,
      (select count(*) from public.sky_giveaway_entries e where e.giveaway_id = g.id) entries,
      exists (select 1 from public.sky_giveaway_entries e where e.giveaway_id = g.id and e.username = public.anonet_current_username()) joined
    from public.sky_giveaways g where g.status = 'active' or g.ends_at > now() - interval '7 days' limit 40
  ) x;
$$;

create or replace function public.sky_giveaways_finish() returns void language plpgsql security definer set search_path = '' as $$
declare g record; ws text[]; n int; share numeric(12,2); u text; rest numeric;
begin
  for g in select * from public.sky_giveaways where status = 'active' and ends_at <= now() for update skip locked loop
    select array_agg(username) into ws from (select username from public.sky_giveaway_entries where giveaway_id = g.id and username <> g.creator order by random() limit g.winners) t;
    n := coalesce(array_length(ws, 1), 0);
    share := null;
    if n = 0 then
      perform public.sky_award(g.creator, 'refund', 'gwr:' || g.id, g.prize, 'Возврат: в розыгрыше никто не участвовал');
    else
      share := trunc(g.prize / n, 2);
      foreach u in array ws loop
        perform public.sky_ensure_main(u);
        perform public.sky_award(u, 'giveaway', 'gw:' || g.id, share, 'Победа в розыгрыше «' || g.title || '»');
      end loop;
      rest := g.prize - share * n;
      if rest >= 0.01 then perform public.sky_award(g.creator, 'refund', 'gwr:' || g.id, rest, 'Остаток призового фонда'); end if;
    end if;
    update public.sky_giveaways set status = 'done', result = json_build_object('winners', coalesce(to_json(ws), '[]'::json), 'share', coalesce(share, 0))::jsonb where id = g.id;
  end loop;
end; $$;

select cron.unschedule('sky-giveaways') where exists (select 1 from cron.job where jobname = 'sky-giveaways');
select cron.schedule('sky-giveaways', '*/5 * * * *', $$select public.sky_giveaways_finish()$$);

revoke execute on function public.sky_charge(uuid, numeric, text, text, text), public.sky_giveaways_finish(), public.sky_check_reaction() from public, anon, authenticated;
revoke execute on function public.sky_buy(uuid, text), public.sky_equip(text, text), public.sky_boost(uuid, uuid), public.sky_send_gift(uuid, text, text, text, boolean),
  public.sky_sell_gift(bigint), public.sky_giveaway_create(uuid, text, numeric, int, int), public.sky_giveaway_join(bigint) from public, anon;
grant execute on function public.sky_buy(uuid, text), public.sky_equip(text, text), public.sky_boost(uuid, uuid), public.sky_send_gift(uuid, text, text, text, boolean),
  public.sky_sell_gift(bigint), public.sky_giveaway_create(uuid, text, numeric, int, int), public.sky_giveaway_join(bigint) to authenticated;
grant execute on function public.sky_user_gifts(text), public.sky_giveaways_list() to anon, authenticated;

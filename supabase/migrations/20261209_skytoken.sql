-- SkyToken: внутренняя валюта Friends.Sky за достижения.
-- Начисляет только сервер (триггеры и расписание); клиенты могут только читать.

create table if not exists public.sky_awards (
  id bigint generated always as identity primary key,
  username text not null,
  kind text not null,
  ref text not null,
  amount numeric(12,2) not null check (amount > 0),
  note text,
  created_at timestamptz not null default now(),
  unique (username, ref)
);
create index if not exists sky_awards_user_idx on public.sky_awards (username, created_at desc);

alter table public.sky_awards enable row level security;
drop policy if exists sky_awards_read on public.sky_awards;
create policy sky_awards_read on public.sky_awards for select to anon, authenticated using (true);
grant select on public.sky_awards to anon, authenticated;
revoke insert, update, delete, truncate on public.sky_awards from anon, authenticated;

-- единая точка начисления; повтор с тем же ref ничего не делает
create or replace function public.sky_award(p_user text, p_kind text, p_ref text, p_amount numeric, p_note text, p_at timestamptz default now())
returns void language plpgsql security definer set search_path = '' as $$
begin
  if p_user is null or p_user = '' then return; end if;
  insert into public.sky_awards (username, kind, ref, amount, note, created_at)
  values (p_user, p_kind, p_ref, p_amount, p_note, coalesce(p_at, now()))
  on conflict (username, ref) do nothing;
end; $$;

-- баланс и прирост за 7 дней
create or replace function public.sky_wallet(p_username text)
returns json language sql stable security definer set search_path = '' as $$
  select json_build_object(
    'username', p_username,
    'balance', coalesce(sum(amount), 0),
    'week', coalesce(sum(amount) filter (where created_at > now() - interval '7 days'), 0),
    'count', count(*)
  ) from public.sky_awards where username = p_username;
$$;

-- ===== триггеры (любая ошибка внутри не ломает сам лайк/пост) =====
create or replace function public.sky_on_post_like() returns trigger language plpgsql security definer set search_path = '' as $$
declare a text; n int;
begin
  begin
    select author_username into a from public.posts where id = new.post_id;
    if a is not null and a <> new.username then
      perform public.sky_award(a, 'like', 'pl:' || new.post_id || ':' || new.username, 0.25, 'Лайк на пост от @' || new.username);
      select count(*) into n from public.post_likes where post_id = new.post_id and username <> a;
      if n >= 5 then perform public.sky_award(a, 'hot5', 'p5:' || new.post_id, 5, 'Пост набрал 5 лайков'); end if;
      if n >= 10 then perform public.sky_award(a, 'hot10', 'p10:' || new.post_id, 15, 'Пост набрал 10 лайков'); end if;
    end if;
  exception when others then null; end;
  return new;
end; $$;

create or replace function public.sky_on_video_like() returns trigger language plpgsql security definer set search_path = '' as $$
declare a text;
begin
  begin
    select author_username into a from public.videos where id = new.video_id;
    if a is not null and a <> new.username then
      perform public.sky_award(a, 'like', 'vl:' || new.video_id || ':' || new.username, 0.25, 'Лайк на видео от @' || new.username);
    end if;
  exception when others then null; end;
  return new;
end; $$;

create or replace function public.sky_on_comment() returns trigger language plpgsql security definer set search_path = '' as $$
declare a text;
begin
  begin
    select author_username into a from public.posts where id = new.post_id;
    if a is not null and a <> new.author_username then
      perform public.sky_award(a, 'comment', 'cm:' || new.id, 0.5, 'Комментарий от @' || new.author_username);
    end if;
  exception when others then null; end;
  return new;
end; $$;

create or replace function public.sky_on_follow() returns trigger language plpgsql security definer set search_path = '' as $$
begin
  begin
    if new.following is not null and new.following <> new.follower then
      perform public.sky_award(new.following, 'follower', 'fl:' || new.follower, 2, 'Новый подписчик @' || new.follower);
    end if;
  exception when others then null; end;
  return new;
end; $$;

create or replace function public.sky_on_post() returns trigger language plpgsql security definer set search_path = '' as $$
begin
  begin
    if coalesce(new.repost_from, '') = '' then
      perform public.sky_award(new.author_username, 'first', 'first_post', 10, 'Первый пост');
    end if;
  exception when others then null; end;
  return new;
end; $$;

create or replace function public.sky_on_video() returns trigger language plpgsql security definer set search_path = '' as $$
begin
  begin perform public.sky_award(new.author_username, 'first', 'first_video', 10, 'Первое видео');
  exception when others then null; end;
  return new;
end; $$;

create or replace function public.sky_on_story() returns trigger language plpgsql security definer set search_path = '' as $$
begin
  begin perform public.sky_award(new.author_username, 'first', 'first_story', 5, 'Первая история');
  exception when others then null; end;
  return new;
end; $$;

drop trigger if exists sky_post_likes on public.post_likes;
create trigger sky_post_likes after insert on public.post_likes for each row execute function public.sky_on_post_like();
drop trigger if exists sky_video_likes on public.video_likes;
create trigger sky_video_likes after insert on public.video_likes for each row execute function public.sky_on_video_like();
drop trigger if exists sky_comments on public.comments;
create trigger sky_comments after insert on public.comments for each row execute function public.sky_on_comment();
drop trigger if exists sky_follows on public.follows;
create trigger sky_follows after insert on public.follows for each row execute function public.sky_on_follow();
drop trigger if exists sky_posts on public.posts;
create trigger sky_posts after insert on public.posts for each row execute function public.sky_on_post();
drop trigger if exists sky_videos on public.videos;
create trigger sky_videos after insert on public.videos for each row execute function public.sky_on_video();
drop trigger if exists sky_stories on public.stories;
create trigger sky_stories after insert on public.stories for each row execute function public.sky_on_story();

-- ===== пост дня и пост недели (по расписанию, время Москвы) =====
create or replace function public.sky_top_posts() returns void language plpgsql security definer set search_path = '' as $$
declare d date := (now() at time zone 'Europe/Moscow')::date - 1; r record; wk text;
begin
  -- пост вчерашнего дня: больше всех лайков от других, минимум 2
  select p.id, p.author_username, count(l.id) n into r
  from public.posts p join public.post_likes l on l.post_id = p.id and l.username <> p.author_username
  where (p.created_at at time zone 'Europe/Moscow')::date = d and coalesce(p.repost_from, '') = ''
  group by p.id, p.author_username having count(l.id) >= 2 order by n desc, p.created_at asc limit 1;
  if r.id is not null then
    perform public.sky_award(r.author_username, 'top_day', 'pod:' || d, 10, 'Самый популярный пост дня (' || to_char(d, 'DD.MM') || ')');
  end if;
  -- по понедельникам: пост прошлой недели, минимум 3 лайка
  if extract(isodow from d + 1) = 1 then
    wk := to_char(d, 'IYYY-IW');
    select p.id, p.author_username, count(l.id) n into r
    from public.posts p join public.post_likes l on l.post_id = p.id and l.username <> p.author_username
    where (p.created_at at time zone 'Europe/Moscow')::date between d - 6 and d and coalesce(p.repost_from, '') = ''
    group by p.id, p.author_username having count(l.id) >= 3 order by n desc, p.created_at asc limit 1;
    if r.id is not null then
      perform public.sky_award(r.author_username, 'top_week', 'potw:' || wk, 50, 'Самый популярный пост недели');
    end if;
  end if;
end; $$;

revoke execute on function public.sky_award(text, text, text, numeric, text, timestamptz) from public, anon, authenticated;
revoke execute on function public.sky_top_posts() from public, anon, authenticated;
revoke execute on function public.sky_on_post_like(), public.sky_on_video_like(), public.sky_on_comment(), public.sky_on_follow(), public.sky_on_post(), public.sky_on_video(), public.sky_on_story() from public, anon, authenticated;
grant execute on function public.sky_wallet(text) to anon, authenticated;

select cron.unschedule('sky-top-posts') where exists (select 1 from cron.job where jobname = 'sky-top-posts');
select cron.schedule('sky-top-posts', '5 21 * * *', $$select public.sky_top_posts()$$); -- 00:05 по Москве

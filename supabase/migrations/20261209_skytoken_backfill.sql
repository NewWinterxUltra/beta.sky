-- SkyToken: исправление (обычные посты хранят repost_from = '') и начисление наград за прошлые действия.
-- Функции sky_on_post и sky_top_posts пересозданы с условием coalesce(repost_from,'') = '' (см. базу).
insert into public.sky_awards (username, kind, ref, amount, note, created_at)
select p.author_username, 'like', 'pl:'||l.post_id||':'||l.username, 0.25, 'Лайк на пост от @'||l.username, p.created_at
from public.post_likes l join public.posts p on p.id=l.post_id where p.author_username<>l.username on conflict (username, ref) do nothing;
insert into public.sky_awards (username, kind, ref, amount, note, created_at)
select v.author_username, 'like', 'vl:'||l.video_id||':'||l.username, 0.25, 'Лайк на видео от @'||l.username, v.created_at
from public.video_likes l join public.videos v on v.id=l.video_id where v.author_username<>l.username on conflict (username, ref) do nothing;
insert into public.sky_awards (username, kind, ref, amount, note, created_at)
select p.author_username, 'comment', 'cm:'||c.id, 0.5, 'Комментарий от @'||c.author_username, c.created_at
from public.comments c join public.posts p on p.id=c.post_id where p.author_username<>c.author_username on conflict (username, ref) do nothing;
insert into public.sky_awards (username, kind, ref, amount, note, created_at)
select f.following, 'follower', 'fl:'||f.follower, 2, 'Новый подписчик @'||f.follower, f.created_at
from public.follows f where f.following<>f.follower on conflict (username, ref) do nothing;
insert into public.sky_awards (username, kind, ref, amount, note, created_at)
select author_username, 'first', 'first_post', 10, 'Первый пост', min(created_at) from public.posts where coalesce(repost_from,'')='' group by author_username on conflict (username, ref) do nothing;
insert into public.sky_awards (username, kind, ref, amount, note, created_at)
select author_username, 'first', 'first_video', 10, 'Первое видео', min(created_at) from public.videos group by author_username on conflict (username, ref) do nothing;
insert into public.sky_awards (username, kind, ref, amount, note, created_at)
select author_username, 'first', 'first_story', 5, 'Первая история', min(created_at) from public.stories group by author_username on conflict (username, ref) do nothing;

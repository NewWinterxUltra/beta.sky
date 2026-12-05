-- Очистка закладок и комментариев к видео при удалении аккаунта, поста или видео.
create or replace function private.anonet_cleanup_user_extras() returns trigger
language plpgsql security definer set search_path = '' as $f$
begin
  delete from public.video_comments where author_username = OLD.username;
  delete from public.saved_items where username = OLD.username;
  return OLD;
end $f$;
create or replace function private.anonet_cleanup_saved_item() returns trigger
language plpgsql security definer set search_path = '' as $f$
begin
  delete from public.saved_items where kind = TG_ARGV[0] and item_id = OLD.id;
  return OLD;
end $f$;
revoke all on function private.anonet_cleanup_user_extras(), private.anonet_cleanup_saved_item() from public, anon, authenticated;
create trigger anonet_cleanup_user_extras after delete on public.users for each row execute function private.anonet_cleanup_user_extras();
create trigger anonet_cleanup_saved_post after delete on public.posts for each row execute function private.anonet_cleanup_saved_item('post');
create trigger anonet_cleanup_saved_video after delete on public.videos for each row execute function private.anonet_cleanup_saved_item('video');

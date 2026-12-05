-- Applied to project ivvklbhmmzenpsowwhyk on 2026-12-05 as migration "lock_down_media_storage".
-- Before: anyone, even signed out, could upload to and delete any file in the media bucket.
-- The client uploads to <auth user id>/<kind>/<file>, so each user may only add and remove files in their own folder.
-- Reading stays public (the bucket serves public URLs). Admin cleanup runs through the edge function (service role).
drop policy if exists "Media write" on storage.objects;
drop policy if exists "Media del" on storage.objects;
drop policy if exists media_insert_own_folder on storage.objects;
drop policy if exists media_delete_own_folder on storage.objects;
create policy media_insert_own_folder on storage.objects for insert to authenticated
  with check (bucket_id = 'media' and (storage.foldername(name))[1] = (select auth.uid())::text);
create policy media_delete_own_folder on storage.objects for delete to authenticated
  using (bucket_id = 'media' and (storage.foldername(name))[1] = (select auth.uid())::text);

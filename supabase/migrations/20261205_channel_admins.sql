-- Администраторы каналов с правами по каждому (уже применено в проекте как channel_admins).
-- Права: публиковать, удалять чужие сообщения, менять название/описание/аватар, добавлять подписчиков.
-- Владелец, тег и список админов меняет только создатель.
create table if not exists public.chat_channel_admins(
 channel_id uuid not null references public.chat_channels(id) on delete cascade,
 username text not null,
 can_post boolean not null default true,
 can_delete_messages boolean not null default false,
 can_edit_info boolean not null default false,
 can_add_members boolean not null default false,
 granted_by text not null,
 created_at timestamptz not null default now(),
 primary key(channel_id,username));
create index if not exists chat_channel_admins_user_idx on public.chat_channel_admins(username);
alter table public.chat_channel_admins enable row level security;
grant select,insert,update,delete on public.chat_channel_admins to authenticated;
revoke truncate,references,trigger on public.chat_channel_admins from anon,authenticated;

create or replace function public.anonet_channel_can(p_channel uuid, p_perm text) returns boolean
language sql stable security definer set search_path = public, pg_temp as $$
  select public.anonet_is_channel_owner(p_channel) or exists (
    select 1 from public.chat_channel_admins a
     where a.channel_id = p_channel and a.username = public.anonet_current_username()
       and case p_perm when 'post' then a.can_post when 'delete' then a.can_delete_messages
                       when 'info' then a.can_edit_info when 'members' then a.can_add_members else false end)
$$;

create or replace function private.anonet_channel_guard() returns trigger
language plpgsql security definer set search_path = '' as $f$
begin
  if (NEW.owner is distinct from OLD.owner or NEW.handle is distinct from OLD.handle)
     and not public.anonet_is_channel_owner(OLD.id)
     and coalesce(current_setting('request.jwt.claim.role', true), '') <> 'service_role' then
    raise exception 'ANONET_OWNER_ONLY_FIELDS';
  end if;
  return NEW;
end $f$;
create or replace function private.anonet_channel_member_left() returns trigger
language plpgsql security definer set search_path = '' as $f$
begin delete from public.chat_channel_admins where channel_id = OLD.channel_id and username = OLD.username; return OLD; end $f$;
create trigger anonet_channel_guard before update on public.chat_channels for each row execute function private.anonet_channel_guard();
create trigger anonet_channel_member_left after delete on public.chat_channel_members for each row execute function private.anonet_channel_member_left();

create policy chat_channel_admins_read on public.chat_channel_admins for select using (true);
create policy chat_channel_admins_insert on public.chat_channel_admins for insert to authenticated
 with check (public.anonet_is_channel_owner(channel_id) and granted_by=(select public.anonet_current_username())
  and exists(select 1 from public.chat_channel_members m where m.channel_id=chat_channel_admins.channel_id and m.username=chat_channel_admins.username));
create policy chat_channel_admins_update on public.chat_channel_admins for update to authenticated
 using (public.anonet_is_channel_owner(channel_id)) with check (public.anonet_is_channel_owner(channel_id));
create policy chat_channel_admins_delete on public.chat_channel_admins for delete to authenticated
 using (public.anonet_is_channel_owner(channel_id) or username=(select public.anonet_current_username()));

-- chat_channels_update_staff: update при праве 'info'; chat_channel_messages: insert при 'post', delete при 'delete';
-- chat_channel_members_insert: сам или при праве 'members' (политики заменены в проекте, см. список в БД).

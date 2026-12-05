-- RLS smoke test. Run inside a transaction and roll back: it seeds rows and switches roles.
-- Prints one line per check: ok / FAIL.
create temp table rls_results(n serial, name text, outcome text);
grant all on rls_results to anon, authenticated;
grant usage on sequence rls_results_n_seq to anon, authenticated;

do $t$
declare
  a text; b text; c text; ua uuid; ub uuid; uc uuid;
  g uuid; ch uuid; dm uuid; gm uuid; p uuid; cm uuid; v uuid; tok text; n int; ok boolean; e text;
begin
  select username, auth_user_id into a, ua from public.users where auth_user_id is not null order by created_at limit 1;
  select username, auth_user_id into b, ub from public.users where auth_user_id is not null and username <> a order by created_at limit 1;
  select username, auth_user_id into c, uc from public.users where auth_user_id is not null and username not in (a, b) order by created_at limit 1;
  -- seed as service role
  perform set_config('request.jwt.claim.role', 'service_role', true);
  update public.users set ban_until = null, mute_until = null where username in (a, b, c);
  insert into public.chat_groups(name, owner) values ('rls test', a) returning id into g;
  insert into public.chat_group_members(group_id, username) values (g, a);
  insert into public.chat_group_messages(group_id, sender, text) values (g, a, 'secret') returning id into gm;
  insert into public.chat_channels(name, owner) values ('rls chan', a) returning id into ch;
  insert into public.messages(sender, receiver, text) values (a, b, 'dm secret') returning id into dm;
  insert into public.posts(author_username, content, likes, reposts, repost_from) values (a, 'rls post', 0, 0, '') returning id into p;
  insert into public.comments(post_id, author_username, text) values (p, c, 'c comment') returning id into cm;
  insert into public.videos(author_username, title, url, views) values (a, 'rls video', 'x', 0) returning id into v;
  insert into public.chat_drafts(username, conversation_key, content) values (a, 'rls:test', 'draft') on conflict do nothing;
  perform set_config('request.jwt.claim.role', '', true);

  -- helper: act as a user
  -- (inline: set role + claims)

  ---------------- as B (outsider of the group)
  perform set_config('request.jwt.claims', json_build_object('sub', ub, 'role', 'authenticated')::text, true);
  perform set_config('request.jwt.claim.sub', ub::text, true);
  execute 'set local role authenticated';

  select count(*) into n from public.chat_group_messages where group_id = g;
  insert into rls_results(name, outcome) values ('outsider cannot read group messages', case when n = 0 then 'ok' else 'FAIL '||n end);
  select count(*) into n from public.chat_groups where id = g;
  insert into rls_results(name, outcome) values ('outsider cannot see group', case when n = 0 then 'ok' else 'FAIL' end);
  begin insert into public.chat_group_messages(group_id, sender, text) values (g, b, 'x'); e := 'FAIL inserted';
  exception when others then e := 'ok'; end;
  insert into rls_results(name, outcome) values ('outsider cannot post to group', e);
  update public.chat_groups set owner = b where id = g; get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('outsider cannot take over group', case when n = 0 then 'ok' else 'FAIL' end);
  begin insert into public.chat_group_members(group_id, username) values (g, b); e := 'FAIL inserted';
  exception when others then e := 'ok'; end;
  insert into rls_results(name, outcome) values ('outsider cannot add self to group', e);

  select count(*) into n from public.messages where id = dm;
  insert into rls_results(name, outcome) values ('receiver reads dm', case when n = 1 then 'ok' else 'FAIL' end);
  update public.messages set read_at = now(), delivered_at = now() where id = dm; get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('receiver marks dm read', case when n = 1 then 'ok' else 'FAIL' end);
  begin update public.messages set text = 'forged' where id = dm; get diagnostics n = row_count; e := case when n = 0 then 'ok' else 'FAIL edited' end;
  exception when others then e := 'ok'; end;
  insert into rls_results(name, outcome) values ('receiver cannot edit dm text', e);
  begin insert into public.messages(sender, receiver, text) values (a, b, 'forged'); e := 'FAIL inserted';
  exception when others then e := 'ok'; end;
  insert into rls_results(name, outcome) values ('cannot send dm as someone else', e);

  begin update public.users set auth_user_id = ub where username = a; e := 'FAIL updated';
  exception when others then e := 'ok'; end;
  insert into rls_results(name, outcome) values ('cannot rewrite auth_user_id', e);
  update public.users set bio = 'hacked' where username = a; get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('cannot edit another profile', case when n = 0 then 'ok' else 'FAIL' end);
  begin update public.users set ban_until = now() + interval '1 day' where username = a; get diagnostics n = row_count; e := case when n = 0 then 'ok' else 'FAIL updated' end;
  exception when others then e := 'ok'; end;
  insert into rls_results(name, outcome) values ('cannot ban someone', e);
  begin perform password from public.users limit 1; e := 'FAIL read';
  exception when others then e := 'ok'; end;
  insert into rls_results(name, outcome) values ('cannot read password column', e);

  delete from public.posts where id = p; get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('cannot delete others post', case when n = 0 then 'ok' else 'FAIL' end);
  begin insert into public.chat_channel_messages(channel_id, sender, text) values (ch, b, 'x'); e := 'FAIL inserted';
  exception when others then e := 'ok'; end;
  insert into rls_results(name, outcome) values ('non-owner cannot post to channel', e);
  delete from public.chat_channels where id = ch; get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('cannot delete others channel', case when n = 0 then 'ok' else 'FAIL' end);
  insert into public.chat_channel_members(channel_id, username) values (ch, b); get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('can subscribe to channel', case when n = 1 then 'ok' else 'FAIL' end);
  begin insert into public.chat_channel_members(channel_id, username) values (ch, c); e := 'FAIL inserted';
  exception when others then e := 'ok'; end;
  insert into rls_results(name, outcome) values ('cannot subscribe someone else', e);
  select count(*) into n from public.chat_drafts where username = a;
  insert into rls_results(name, outcome) values ('cannot read others drafts', case when n = 0 then 'ok' else 'FAIL' end);
  insert into public.chat_drafts(username, conversation_key, content, updated_at) values (b, 'rls:own', 'mine', now())
    on conflict (username, conversation_key) do update set content = excluded.content; get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('can save own draft', case when n = 1 then 'ok' else 'FAIL' end);
  ok := public.anonet_increment_video_views(v);
  insert into rls_results(name, outcome) values ('video view counted', case when ok then 'ok' else 'FAIL' end);
  insert into public.chat_message_reactions(scope, message_id, user_name, emoji) values ('direct', dm, b, '👍'); get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('receiver reacts on dm', case when n = 1 then 'ok' else 'FAIL' end);
  select count(*) into n from public.posts where id = p;
  insert into rls_results(name, outcome) values ('posts readable', case when n = 1 then 'ok' else 'FAIL' end);

  ---------------- as A (group owner)
  execute 'reset role';
  perform set_config('request.jwt.claims', json_build_object('sub', ua, 'role', 'authenticated')::text, true);
  perform set_config('request.jwt.claim.sub', ua::text, true);
  execute 'set local role authenticated';
  tok := public.chat_group_invite_link(g, false);
  insert into rls_results(name, outcome) values ('owner gets invite link', case when length(tok) = 40 then 'ok' else 'FAIL' end);
  update public.chat_groups set description = 'd' where id = g; get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('owner edits group', case when n = 1 then 'ok' else 'FAIL' end);
  insert into public.chat_channel_messages(channel_id, sender, text) values (ch, a, 'post'); get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('owner posts to channel', case when n = 1 then 'ok' else 'FAIL' end);
  delete from public.comments where id = cm; get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('post author deletes comment on own post', case when n = 1 then 'ok' else 'FAIL' end);
  update public.users set bio = bio where auth_user_id = ua; get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('edit own profile', case when n = 1 then 'ok' else 'FAIL' end);
  select count(*) into n from public.messages where id = dm and read_at is not null;
  insert into rls_results(name, outcome) values ('sender sees read tick', case when n = 1 then 'ok' else 'FAIL' end);
  update public.messages set text = 'edited', edited_at = now() where id = dm; get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('sender edits dm', case when n = 1 then 'ok' else 'FAIL' end);
  select count(*) into n from public.chat_message_reactions where message_id = dm;
  insert into rls_results(name, outcome) values ('sender sees reaction', case when n = 1 then 'ok' else 'FAIL' end);

  ---------------- as C: join by link
  execute 'reset role';
  perform set_config('request.jwt.claims', json_build_object('sub', uc, 'role', 'authenticated')::text, true);
  perform set_config('request.jwt.claim.sub', uc::text, true);
  execute 'set local role authenticated';
  select count(*) into n from public.messages where id = dm;
  insert into rls_results(name, outcome) values ('third party cannot read dm', case when n = 0 then 'ok' else 'FAIL' end);
  select count(*) into n from public.chat_message_reactions where message_id = dm;
  insert into rls_results(name, outcome) values ('third party cannot see dm reaction', case when n = 0 then 'ok' else 'FAIL' end);
  perform public.chat_group_join(tok);
  select count(*) into n from public.chat_group_messages where group_id = g;
  insert into rls_results(name, outcome) values ('joined member reads group', case when n = 1 then 'ok' else 'FAIL' end);
  insert into public.chat_group_messages(group_id, sender, text) values (g, c, 'hi') returning id into gm; get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('joined member posts to group', case when n = 1 then 'ok' else 'FAIL' end);
  select count(*) into n from public.chat_group_members where group_id = g;
  insert into rls_results(name, outcome) values ('member sees member list', case when n = 2 then 'ok' else 'FAIL '||n end);
  delete from public.chat_group_members where group_id = g and username = c; get diagnostics n = row_count;
  insert into rls_results(name, outcome) values ('member leaves group', case when n = 1 then 'ok' else 'FAIL' end);

  ---------------- anon
  execute 'reset role';
  perform set_config('request.jwt.claims', json_build_object('role', 'anon')::text, true);
  perform set_config('request.jwt.claim.sub', '', true);
  execute 'set local role anon';
  select count(*) into n from public.posts where id = p;
  insert into rls_results(name, outcome) values ('anon reads posts', case when n = 1 then 'ok' else 'FAIL' end);
  select count(*) into n from public.users;
  insert into rls_results(name, outcome) values ('anon reads public users', case when n > 0 then 'ok' else 'FAIL' end);
  select count(*) into n from public.messages;
  insert into rls_results(name, outcome) values ('anon cannot read dms', case when n = 0 then 'ok' else 'FAIL' end);
  begin perform contact_email from public.users limit 1; e := 'FAIL read';
  exception when others then e := 'ok'; end;
  insert into rls_results(name, outcome) values ('anon cannot read emails', e);
  begin delete from public.posts where id = p; get diagnostics n = row_count; e := case when n = 0 then 'ok' else 'FAIL deleted' end;
  exception when others then e := 'ok'; end;
  insert into rls_results(name, outcome) values ('anon cannot delete posts', e);
  begin insert into public.posts(author_username, content) values (a, 'anon post'); e := 'FAIL inserted';
  exception when others then e := 'ok'; end;
  insert into rls_results(name, outcome) values ('anon cannot publish', e);
  execute 'reset role';
end $t$;

select string_agg(outcome || '  ' || name, E'\n' order by n) as results from rls_results;

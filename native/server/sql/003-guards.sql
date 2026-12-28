create function app.confirmed() returns boolean language sql stable security definer set search_path = app, pg_temp as
$$ select exists (select from app.members where id = app.me() and confirmed_at is not null and closed_at is null and held_at is null) $$;

create function app.apart(other uuid) returns boolean language sql stable security definer set search_path = app, pg_temp as
$$ select exists (select from app.blocks where member_id = app.me() and other_id = other)
       or exists (select from app.blocks where member_id = other and other_id = app.me()) $$;

create function app.known(other uuid) returns boolean language sql stable security definer set search_path = app, pg_temp as
$$ select exists (select from app.met where member_id = app.me() and other_id = other)
       or exists (select from app.rooms where a = least(app.me(), other) and b = greatest(app.me(), other)) $$;

create function app.wrote(other uuid) returns boolean language sql stable security definer set search_path = app, pg_temp as
$$ select exists (select from app.rooms where a = least(app.me(), other) and b = greatest(app.me(), other)) $$;

create function app.sees(other uuid) returns boolean language sql stable security definer set search_path = app, pg_temp as
$$ select app.confirmed() and app.known(other) and not app.apart(other)
      and exists (select from app.members where id = other and closed_at is null and held_at is null) $$;

create function app.cards(ids uuid[]) returns table (
  id uuid, name text, age int, "from" text, "livesIn" text, interests text[], moments jsonb, "photoHidden" boolean, "hasPhoto" boolean, state text, key text
) language sql stable security definer set search_path = app, pg_temp as
$$ with me as materialized (select app.me() as id where app.confirmed()),
  open as (
    select m.id, m.born from me cross join unnest(ids) as wanted (id) join app.members m on m.id = wanted.id and m.closed_at is null and m.held_at is null
    where (exists (select from app.met k where k.member_id = me.id and k.other_id = m.id)
        or exists (select from app.rooms r where r.a = least(me.id, m.id) and r.b = greatest(me.id, m.id)))
      and not exists (select from app.blocks x where x.member_id = me.id and x.other_id = m.id)
      and not exists (select from app.blocks x where x.member_id = m.id and x.other_id = me.id)
  )
  select p.member_id, p.name, extract(year from age((now() at time zone 'America/Port-au-Prince')::date, o.born))::int,
    p.comes_from, p.lives_in, p.interests, p.moments, p.photo_hidden, p.photo is not null,
    case when p.photo is null then 'none' when see.ok then 'open' else 'hidden' end, case when see.ok then p.photo end
  from open o join app.profiles p on p.member_id = o.id
  cross join lateral (select not p.photo_hidden or exists (select from app.shown s where s.member_id = p.member_id and s.viewer_id = (select id from me)) as ok) see $$;

create function app.draw(today date, size int) returns setof uuid language plpgsql security definer set search_path = app, pg_temp as $$
declare
  mine app.members;
  card app.profiles;
  past uuid[];
begin
  if not app.confirmed() then raise exception 'confirm' using errcode = 'VN409'; end if;
  perform pg_advisory_xact_lock(hashtextextended(app.me()::text, 1));
  return query select m.other_id from app.met m join app.members o on o.id = m.other_id and o.closed_at is null and o.held_at is null
    where m.member_id = app.me() and m.day = today and not app.apart(m.other_id) order by m.place;
  if found or exists (select from app.met where member_id = app.me() and day = today) then return; end if;

  select * into mine from app.members where id = app.me();
  select * into card from app.profiles where member_id = app.me();
  if card.member_id is null or mine.gender is null then raise exception 'profile' using errcode = 'VN409'; end if;

  past := array(select k.other_id from app.met k where k.member_id = mine.id
    union all select x.other_id from app.blocks x where x.member_id = mine.id
    union all select x.member_id from app.blocks x where x.other_id = mine.id);

  return query
  with pool as (
    select near.id from unnest(case when mine.seeking is null then array['female', 'male'] else array[mine.seeking] end) as looking (gender)
    cross join (values (mine.gender), ('any')) as back (seeking)
    cross join lateral (
      select m.id from app.members m
      where m.gender = looking.gender and coalesce(m.seeking, 'any') = back.seeking
        and m.confirmed_at is not null and m.closed_at is null and m.held_at is null and m.gender is not null and m.id <> mine.id
        and m.id <> all (past)
      order by m.active_at desc limit 60
    ) near
  ), ranked as (
    select p.member_id,
      least(3, (select count(*) from unnest(p.interests) i where i = any (card.interests)))
        + case when p.lives_key <> '' and p.lives_key = card.lives_key then 2 else 0 end
        + case when p.from_key <> '' and p.from_key = card.from_key then 1 else 0 end
        + case when jsonb_array_length(p.moments) > 0 then 2 else 0 end + random() as score
    from pool join app.profiles p on p.member_id = pool.id
    order by score desc limit size
  ), kept as (
    insert into app.met (member_id, other_id, day, place)
    select mine.id, member_id, today, row_number() over (order by score desc) from ranked
    returning other_id, place
  )
  select other_id from kept order by place;
end $$;

create function app.say(other uuid, line uuid, said text, prompt text) returns table (at timestamptz, fresh boolean)
language plpgsql security definer set search_path = app, pg_temp as $$
declare
  room app.rooms;
  me uuid := app.me();
  i_am_a boolean := app.me() < other;
  moment timestamptz;
begin
  if other = me or not app.confirmed() then raise exception 'closed' using errcode = 'VN403'; end if;
  perform pg_advisory_xact_lock(hashtextextended(least(me, other)::text || greatest(me, other)::text, 2));
  select * into room from app.rooms r where r.a = least(me, other) and r.b = greatest(me, other);

  if room.id is not null then
    select m.at into moment from app.messages m where m.room_id = room.id and m.id = line and m.from_a = i_am_a and m.at > now() - interval '30 days';
    if moment is not null then return query select moment, false; return; end if;
  end if;

  if app.apart(other) or not exists (select from app.profiles where member_id = other)
     or not exists (select from app.members where id = other and closed_at is null and held_at is null)
     or room.closed_by is not null or room.left_at is not null then
    raise exception 'closed' using errcode = 'VN403';
  end if;

  moment := clock_timestamp();
  if room.id is null then
    if not exists (select from app.met where member_id = me and other_id = other) then raise exception 'closed' using errcode = 'VN403'; end if;
    insert into app.rooms (a, b, first, last, last_by, last_at, unread_a, unread_b)
    values (least(me, other), greatest(me, other), me, left(replace(said, E'\n', ' '), 140), me, moment,
      case when i_am_a then 0 else 1 end, case when i_am_a then 1 else 0 end)
    returning * into room;
  else
    if room.first = me and not room.answered then raise exception 'wait' using errcode = 'VN409'; end if;
    moment := greatest(moment, room.last_at + interval '1 microsecond');
    update app.rooms set last = left(replace(said, E'\n', ' '), 140), last_by = me, last_at = moment, answered = answered or first <> me,
      unread_a = unread_a + case when i_am_a then 0 else 1 end, unread_b = unread_b + case when i_am_a then 1 else 0 end
    where id = room.id;
  end if;
  insert into app.messages (room_id, at, id, from_a, about, body) values (room.id, moment, line, i_am_a, prompt, said);
  insert into app.jobs (kind, data) select 'knock', jsonb_build_object('to', other, 'chat', me)
    where exists (select from app.devices where member_id = other);
  perform pg_notify('live', jsonb_build_object('to', jsonb_build_array(other, me), 'chat', jsonb_build_array(me, other))::text);
  return query select moment, true;
end $$;

create function app.seen(other uuid) returns void language sql security definer set search_path = app, pg_temp as
$$ update app.rooms set unread_a = case when a = app.me() then 0 else unread_a end, unread_b = case when b = app.me() then 0 else unread_b end
   where a = least(app.me(), other) and b = greatest(app.me(), other)
     and case when a = app.me() then unread_a else unread_b end > 0 $$;

create function app.block(other uuid, called text, why text) returns void language plpgsql security definer set search_path = app, pg_temp as $$
begin
  if not exists (select from app.members where id = other) or not app.known(other) then raise exception 'closed' using errcode = 'VN403'; end if;
  insert into app.blocks (member_id, other_id, name, reason) values (app.me(), other, called, why) on conflict do nothing;
  delete from app.shown where member_id = app.me() and viewer_id = other;
  update app.rooms set closed_by = app.me() where a = least(app.me(), other) and b = greatest(app.me(), other) and closed_by is null;
  perform pg_notify('live', jsonb_build_object('to', jsonb_build_array(other), 'chat', jsonb_build_array(app.me()))::text);
end $$;

create function app.unblock(other uuid) returns void language plpgsql security definer set search_path = app, pg_temp as $$
begin
  delete from app.blocks where member_id = app.me() and other_id = other;
  update app.rooms set closed_by = case when exists (select from app.blocks where member_id = other and other_id = app.me()) then other end
    where a = least(app.me(), other) and b = greatest(app.me(), other) and closed_by = app.me();
  perform pg_notify('live', jsonb_build_object('to', jsonb_build_array(other), 'chat', jsonb_build_array(app.me()))::text);
end $$;

create function app.report(report uuid, other uuid, kind text, said text, with_chat boolean) returns void
language plpgsql security definer set search_path = app, pg_temp as $$
begin
  if exists (select from app.reports where id = report and reporter_id = app.me()) then return; end if;
  if not app.known(other) then raise exception 'closed' using errcode = 'VN403'; end if;
  insert into app.reports (id, reporter_id, about_id, about_name, about_email, about_left_at, harm, words, lines)
  select report, app.me(), other, coalesce(p.name, g.name, ''), m.email, m.closed_at, kind, said,
    case when with_chat then coalesce((
      select jsonb_agg(jsonb_build_object('id', l.id, 'by', case when l.from_a then r.a else r.b end, 'text', l.body, 'at', l.at) order by l.at)
      from app.rooms r cross join lateral (select * from app.messages x where x.room_id = r.id order by x.at desc limit 30) l
      where r.a = least(app.me(), other) and r.b = greatest(app.me(), other)), '[]') else '[]' end
  from app.members m left join app.profiles p on p.member_id = m.id left join app.left_members g on g.member_id = m.id where m.id = other;
end $$;

create function app.leave() returns void language plpgsql security definer set search_path = app, pg_temp as $$
declare
  me uuid := app.me();
  picture text;
  called text;
  others uuid[];
begin
  select photo, name into picture, called from app.profiles where member_id = me;
  update app.reports set about_left_at = now(), about_name = coalesce(called, about_name), about_email = (select email from app.members where id = me)
    where about_id = me;
  if picture is not null then insert into app.jobs (kind, data) values ('erase', jsonb_build_object('photo', picture)); end if;
  insert into app.left_members (member_id, name) values (me, coalesce(called, ''));
  update app.rooms set left_at = now(), unread_a = 0, unread_b = 0, last = '' where me in (a, b);
  select array_agg(case when a = me then b else a end) into others from app.rooms where me in (a, b);
  delete from app.profiles where member_id = me;
  delete from app.sessions where member_id = me;
  delete from app.devices where member_id = me;
  delete from app.locks where member_id = me;
  delete from app.codes where member_id = me;
  delete from app.shown where me in (member_id, viewer_id);
  update app.members set closed_at = now(), password = '', born = null, gender = null, seeking = null where id = me;
  if others is not null then
    perform pg_notify('live', jsonb_build_object('to', to_jsonb(part), 'chat', jsonb_build_array(me))::text)
      from (select array_agg(o) as part from unnest(others) with ordinality u (o, n) group by (n - 1) / 100) parts;
  end if;
end $$;

create function app.forget(older interval) returns int language plpgsql security definer set search_path = app, pg_temp as $$
declare gone uuid[];
begin
  select array_agg(id) into gone from (select id from app.members where closed_at < now() - older order by closed_at limit 500) old;
  if gone is null then return 0; end if;
  delete from app.met where other_id = any (gone);
  delete from app.members where id = any (gone);
  return cardinality(gone);
end $$;

create function app.enter(address text) returns table (id uuid, password text, confirmed boolean, lock boolean, held boolean)
language sql stable security definer set search_path = app, pg_temp as
$$ select m.id, m.password, m.confirmed_at is not null, coalesce(l.is_on, false), m.held_at is not null
   from app.members m left join app.locks l on l.member_id = m.id where m.email = lower(address) and m.closed_at is null $$;

create function app.whose(hash bytea) returns table (id uuid, email text, confirmed boolean, passed boolean, lock boolean, proved_at timestamptz, seen_at timestamptz)
language sql stable security definer set search_path = app, pg_temp as
$$ select m.id, m.email, m.confirmed_at is not null, s.passed, coalesce(l.is_on, false), s.proved_at, s.seen_at
   from app.sessions s join app.members m on m.id = s.member_id left join app.locks l on l.member_id = m.id
   where s.token = hash and m.closed_at is null and m.held_at is null and s.seen_at > now() - interval '60 days' $$;

create function app.answer(who uuid, wanted text, given bytea) returns boolean language plpgsql security definer set search_path = app, pg_temp as $$
declare kept app.codes;
begin
  select * into kept from app.codes where member_id = who and kind = wanted for update;
  if kept.member_id is null or kept.until < now() or kept.wrong >= 5 then return false; end if;
  if kept.hash <> given then
    update app.codes set wrong = wrong + 1 where member_id = who and kind = wanted;
    return false;
  end if;
  delete from app.codes where member_id = who and kind = wanted;
  update app.members set confirmed_at = coalesce(confirmed_at, now()) where id = who;
  return true;
end $$;

create function app.age_of(who uuid) returns int language sql stable security definer set search_path = app, pg_temp as
$$ select extract(year from age((now() at time zone 'America/Port-au-Prince')::date, born))::int from app.members where id = who and id = app.me() $$;

create function app.count(what text, span interval, most int) returns boolean language sql security definer set search_path = app, pg_temp as
$$ insert into app.counts as c (key, slot, n) values (what, to_timestamp(floor(extract(epoch from now()) / extract(epoch from span)) * extract(epoch from span)), 1)
   on conflict (key, slot) do update set n = c.n + 1 returning n <= most $$;

alter table app.members enable row level security;
alter table app.left_members enable row level security;
alter table app.sessions enable row level security;
alter table app.codes enable row level security;
alter table app.locks enable row level security;
alter table app.profiles enable row level security;
alter table app.met enable row level security;
alter table app.shown enable row level security;
alter table app.blocks enable row level security;
alter table app.rooms enable row level security;
alter table app.messages enable row level security;
alter table app.reports enable row level security;
alter table app.devices enable row level security;
alter table app.jobs enable row level security;
alter table app.counts enable row level security;

create policy own on app.members using (id = app.me()) with check (id = app.me());
create policy own on app.sessions using (member_id = app.me()) with check (member_id = app.me());
create policy own on app.codes using (member_id = app.me()) with check (member_id = app.me());
create policy own on app.locks using (member_id = app.me()) with check (member_id = app.me());
create policy own on app.profiles using (member_id = app.me()) with check (member_id = app.me());
create policy others on app.profiles for select using (app.sees(member_id));
create policy own on app.met for select using (member_id = app.me());
create policy own on app.shown using (member_id = app.me()) with check (member_id = app.me() and app.known(viewer_id));
create policy own on app.blocks for select using (member_id = app.me());
create policy mine on app.rooms for select using (app.me() in (a, b) and left_at is null);
create policy met on app.left_members for select using (app.wrote(member_id));
create policy mine on app.messages for select using (exists (
  select from app.rooms r where r.id = room_id and app.me() in (r.a, r.b) and r.left_at is null and coalesce(r.closed_by, app.me()) = app.me()));
create policy own on app.devices using (member_id = app.me()) with check (member_id = app.me());

do $$ begin
  if not exists (select from pg_roles where rolname = 'vibenou_api') then create role vibenou_api login; end if;
  if not exists (select from pg_roles where rolname = 'vibenou_desk') then create role vibenou_desk login; end if;
end $$;

revoke all on all functions in schema app from public;
grant usage on schema app to vibenou_api, vibenou_desk;
grant execute on all functions in schema app to vibenou_api;
grant insert (id, email, password, language) on app.members to vibenou_api;
grant select (id, email, confirmed_at, born, language, gender, seeking, created_at, active_at) on app.members to vibenou_api;
grant update (password, born, language, gender, seeking, active_at) on app.members to vibenou_api;
grant select, insert, update, delete on app.sessions, app.locks to vibenou_api;
grant select, insert, update on app.codes to vibenou_api;
grant select, insert on app.profiles to vibenou_api;
grant update (name, comes_from, lives_in, from_key, lives_key, interests, moments, photo_hidden, photo, updated_at) on app.profiles to vibenou_api;
grant select on app.left_members, app.met, app.blocks, app.rooms, app.messages to vibenou_api;
grant select, insert, delete on app.shown to vibenou_api;
grant select, insert, update, delete on app.devices to vibenou_api;

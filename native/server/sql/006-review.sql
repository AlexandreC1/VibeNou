create table app.staff (
  member_id uuid primary key references app.members on delete cascade,
  role text not null check (role in ('moderator', 'admin')),
  at timestamptz not null default now()
);

create table app.desks (
  token bytea primary key,
  member_id uuid not null references app.staff on delete cascade,
  made_at timestamptz not null default now(),
  seen_at timestamptz not null default now()
);

create table app.audit (
  id bigint generated always as identity primary key,
  at timestamptz not null default now(),
  who uuid,
  who_email text not null default '',
  did text not null check (did in ('sign-in', 'wrong', 'sign-out', 'list', 'open', 'log', 'close', 'hold', 'free', 'grant', 'remove')),
  report uuid,
  about uuid,
  about_email text not null default '',
  more text not null default ''
);
create index on app.audit (at desc);

create table app.barred (
  mark bytea primary key,
  about uuid,
  at timestamptz not null default now()
);

alter table app.staff enable row level security;
alter table app.desks enable row level security;
alter table app.audit enable row level security;
alter table app.barred enable row level security;

create function app.still() returns trigger language plpgsql as $$
begin
  if tg_op = 'DELETE' and old.at < now() - interval '12 months' then return old; end if;
  raise exception 'the log only grows';
end $$;
create trigger still before update or delete on app.audit for each row execute function app.still();

create function app.tidy(older interval) returns void language sql security definer set search_path = app, pg_temp as
$$ delete from app.audit where at < now() - greatest(older, interval '12 months');
   delete from app.desks where seen_at < now() - interval '30 minutes' or made_at < now() - interval '12 hours' $$;

create function app.barred(given bytea) returns boolean language sql stable security definer set search_path = app, pg_temp as
$$ select exists (select from app.barred where mark = given) $$;

create function app.staff_enter(address text) returns table (id uuid, password text, secret bytea, codes text[], used bigint, wrong int, turns int, until_ms float8)
language sql stable security definer set search_path = app, pg_temp as
$$ select m.id, m.password, l.secret, l.codes, l.used, l.wrong, l.turns, coalesce(extract(epoch from l.until) * 1000, 0)::float8
   from app.members m join app.staff s on s.member_id = m.id join app.locks l on l.member_id = m.id and l.is_on
   where m.email = lower(address) and m.confirmed_at is not null and m.closed_at is null and m.held_at is null $$;

create function app.staff_tried(who uuid, old_codes text[], old_used bigint, old_wrong int, old_turns int, new_codes text[], new_used bigint, new_wrong int, new_turns int, until_ms float8)
returns boolean language plpgsql security definer set search_path = app, pg_temp as $$
begin
  update app.locks set codes = new_codes, used = new_used, wrong = new_wrong, turns = new_turns, until = to_timestamp(until_ms / 1000)
    where member_id = who and is_on and codes = old_codes and used = old_used and wrong = old_wrong and turns = old_turns
      and exists (select from app.staff where member_id = who);
  return found;
end $$;

create function app.staff_open(who uuid, hash bytea) returns void language plpgsql security definer set search_path = app, pg_temp as $$
begin
  insert into app.desks (token, member_id) values (hash, who);
  insert into app.audit (who, who_email, did) select id, email, 'sign-in' from app.members where id = who;
end $$;

create function app.staff_wrong(address text) returns void language sql security definer set search_path = app, pg_temp as
$$ insert into app.audit (who, who_email, did) select m.id, m.email, 'wrong' from app.members m join app.staff s on s.member_id = m.id where m.email = lower(address) and m.closed_at is null $$;

create function app.staff_of(hash bytea) returns table (id uuid, email text, role text) language plpgsql security definer set search_path = app, pg_temp as $$
#variable_conflict use_column
begin
  update app.desks set seen_at = now() where token = hash and seen_at > now() - interval '30 minutes' and made_at > now() - interval '12 hours';
  if not found then raise exception 'out' using errcode = 'VN401'; end if;
  return query select m.id, m.email, s.role from app.desks d join app.staff s on s.member_id = d.member_id join app.members m on m.id = d.member_id
    join app.locks l on l.member_id = m.id and l.is_on where d.token = hash and m.closed_at is null and m.held_at is null;
  if not found then raise exception 'out' using errcode = 'VN401'; end if;
end $$;

create function app.staff_close(hash bytea) returns void language plpgsql security definer set search_path = app, pg_temp as $$
declare me record;
begin
  select * into me from app.staff_of(hash);
  delete from app.desks where token = hash;
  insert into app.audit (who, who_email, did) values (me.id, me.email, 'sign-out');
end $$;

create function app.review_list(hash bytea, done boolean, skip int) returns table (
  id uuid, harm text, words text, at timestamptz, about_name text, about_left boolean, held boolean, others int, outcome text, closed_at timestamptz
) language plpgsql security definer set search_path = app, pg_temp as $$
#variable_conflict use_column
declare me record;
begin
  select * into me from app.staff_of(hash);
  insert into app.audit (who, who_email, did, more) values (me.id, me.email, 'list', case when done then 'done' else 'waiting' end);
  return query select r.id, r.harm, left(r.words, 160), r.at, r.about_name, r.about_left_at is not null, coalesce(m.held_at is not null, false),
      (select count(*)::int from app.reports o where o.about_id = r.about_id and o.id <> r.id), r.outcome, r.closed_at
    from app.reports r left join app.members m on m.id = r.about_id
    where (r.closed_at is not null) = done
    order by case when done then null else r.harm <> 'underage' end, case when done then null else r.at end, r.closed_at desc
    limit 51 offset skip;
end $$;

create function app.review_open(hash bytea, wanted uuid) returns jsonb language plpgsql security definer set search_path = app, pg_temp as $$
declare
  me record;
  r app.reports;
  found_one jsonb;
begin
  select * into me from app.staff_of(hash);
  select * into r from app.reports where id = wanted;
  if r.id is null then return null; end if;
  insert into app.audit (who, who_email, did, report, about, about_email) values (me.id, me.email, 'open', r.id, r.about_id, r.about_email);
  select jsonb_build_object(
    'id', r.id, 'harm', r.harm, 'words', r.words, 'at', r.at, 'lines', r.lines, 'outcome', r.outcome, 'note', r.note, 'closedAt', r.closed_at,
    'about', jsonb_build_object('id', r.about_id, 'name', coalesce(p.name, r.about_name), 'email', r.about_email, 'leftAt', r.about_left_at, 'heldAt', a.held_at, 'joinedAt', a.created_at,
      'age', extract(year from age((now() at time zone 'America/Port-au-Prince')::date, a.born))::int, 'from', p.comes_from, 'livesIn', p.lives_in, 'moments', p.moments, 'photo', p.photo,
      'staff', exists (select from app.staff s where s.member_id = r.about_id)),
    'by', jsonb_build_object('id', r.reporter_id, 'name', coalesce(q.name, ''), 'sent', (select count(*) from app.reports o where o.reporter_id = r.reporter_id)),
    'others', coalesce((select jsonb_agg(jsonb_build_object('id', o.id, 'harm', o.harm, 'at', o.at, 'outcome', o.outcome) order by o.at desc) from app.reports o where o.about_id = r.about_id and o.id <> r.id), '[]')
  ) into found_one
  from (select 1) one left join app.members a on a.id = r.about_id left join app.profiles p on p.member_id = r.about_id left join app.profiles q on q.member_id = r.reporter_id;
  return found_one;
end $$;

create function app.review_close(hash bytea, wanted uuid, hold boolean, said text, given bytea) returns void language plpgsql security definer set search_path = app, pg_temp as $$
declare
  me record;
  r app.reports;
begin
  select * into me from app.staff_of(hash);
  select * into r from app.reports where id = wanted for update;
  if r.id is null then raise exception 'none' using errcode = 'VN404'; end if;
  if r.closed_at is not null then raise exception 'closed' using errcode = 'VN409'; end if;
  if hold then
    if exists (select from app.staff where member_id = r.about_id) then raise exception 'staff' using errcode = 'VN409'; end if;
    insert into app.barred (mark, about) values (given, r.about_id) on conflict do nothing;
    update app.members set held_at = coalesce(held_at, now()) where id = r.about_id;
    delete from app.sessions where member_id = r.about_id;
    delete from app.devices where member_id = r.about_id;
    if r.about_id is not null then perform pg_notify('live', jsonb_build_object('to', jsonb_build_array(r.about_id), 'gone', true)::text); end if;
  end if;
  update app.reports set closed_at = now(), outcome = case when hold then 'held' else 'nothing' end, note = said where id = r.id;
  insert into app.audit (who, who_email, did, report, about, about_email, more)
    values (me.id, me.email, case when hold then 'hold' else 'close' end, r.id, r.about_id, r.about_email, said);
end $$;

create function app.review_free(hash bytea, wanted uuid, said text, given bytea) returns void language plpgsql security definer set search_path = app, pg_temp as $$
declare
  me record;
  r app.reports;
begin
  select * into me from app.staff_of(hash);
  select * into r from app.reports where id = wanted;
  if r.id is null then raise exception 'none' using errcode = 'VN404'; end if;
  update app.members set held_at = null where id = r.about_id;
  delete from app.barred where mark = given;
  insert into app.audit (who, who_email, did, report, about, about_email, more) values (me.id, me.email, 'free', r.id, r.about_id, r.about_email, said);
end $$;

create function app.review_email(hash bytea, wanted uuid) returns text language plpgsql security definer set search_path = app, pg_temp as $$
begin
  perform app.staff_of(hash);
  return (select about_email from app.reports where id = wanted);
end $$;

create function app.review_log(hash bytea, skip int) returns table (at timestamptz, who_email text, did text, report uuid, about_email text, more text)
language plpgsql security definer set search_path = app, pg_temp as $$
#variable_conflict use_column
declare me record;
begin
  select * into me from app.staff_of(hash);
  insert into app.audit (who, who_email, did) values (me.id, me.email, 'log');
  return query select a.at, a.who_email, a.did, a.report, a.about_email, a.more from app.audit a order by a.id desc limit 101 offset skip;
end $$;

do $$ begin
  if not exists (select from pg_roles where rolname = 'vibenou_review') then create role vibenou_review login; end if;
end $$;
revoke all on function app.still, app.tidy, app.barred, app.staff_enter, app.staff_tried, app.staff_open, app.staff_wrong, app.staff_of, app.staff_close,
  app.review_list, app.review_open, app.review_close, app.review_free, app.review_email, app.review_log from public;
grant usage on schema app to vibenou_review;
grant execute on function app.barred to vibenou_api;
grant execute on function app.tidy to vibenou_desk;
grant execute on function app.count, app.staff_enter, app.staff_tried, app.staff_open, app.staff_wrong, app.staff_of, app.staff_close,
  app.review_list, app.review_open, app.review_close, app.review_free, app.review_email, app.review_log to vibenou_review;

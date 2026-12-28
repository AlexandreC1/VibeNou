create table app.checks (
  id bigint generated always as identity primary key,
  kind text not null,
  ok boolean not null,
  data jsonb not null,
  at timestamptz not null default now()
);
create index on app.checks (kind, at desc);
alter table app.checks enable row level security;

create table app.warned (
  what text primary key,
  at timestamptz not null
);
alter table app.warned enable row level security;

create function app.warn(called text, words text, every interval) returns boolean language plpgsql security definer set search_path = app, pg_temp as $$
declare fresh boolean;
begin
  insert into app.warned as w (what, at) values (called, now()) on conflict (what) do update set at = now() where w.at < now() - every
  returning true into fresh;
  if fresh then insert into app.jobs (kind, data) values ('warn', jsonb_build_object('what', called, 'words', words)); end if;
  return coalesce(fresh, false);
end $$;
revoke all on function app.warn from public;

create function app.tell() returns trigger language plpgsql security definer set search_path = app, pg_temp as $$
begin
  perform app.warn('report', 'A member sent a new report.', '15 minutes');
  return new;
end $$;
create trigger tell after insert on app.reports for each row execute function app.tell();

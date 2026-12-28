create table app.rooms (
  id bigint generated always as identity primary key,
  a uuid not null references app.members on delete cascade,
  b uuid not null references app.members on delete cascade,
  first uuid not null,
  answered boolean not null default false,
  last text not null,
  last_by uuid not null,
  last_at timestamptz not null,
  unread_a int not null default 0,
  unread_b int not null default 0,
  closed_by uuid,
  left_at timestamptz,
  unique (a, b),
  check (a < b)
);
create index on app.rooms (a, last_at desc);
create index on app.rooms (b, last_at desc);

create table app.messages (
  room_id bigint not null references app.rooms on delete cascade,
  at timestamptz not null,
  id uuid not null,
  from_a boolean not null,
  about text check (length(about) between 1 and 40),
  body text not null check (length(body) between 1 and 2000),
  primary key (room_id, at, id)
);

create table app.reports (
  id uuid primary key,
  reporter_id uuid references app.members on delete set null,
  about_id uuid references app.members on delete set null,
  about_name text not null default '',
  about_email text not null default '',
  about_left_at timestamptz,
  harm text not null check (harm in ('spam', 'harassment', 'inappropriate', 'fake', 'underage', 'other')),
  words text not null check (length(words) between 1 and 500),
  lines jsonb not null default '[]' check (jsonb_typeof(lines) = 'array' and jsonb_array_length(lines) <= 30),
  at timestamptz not null default now(),
  closed_at timestamptz,
  outcome text check (outcome in ('nothing', 'held')),
  note text not null default '' check (length(note) <= 1000),
  check ((closed_at is null) = (outcome is null)),
  check (reporter_id <> about_id)
);
create index on app.reports (at) where closed_at is null;
create index on app.reports (closed_at desc) where closed_at is not null;
create index on app.reports (about_id);

create table app.devices (
  member_id uuid not null references app.members on delete cascade,
  id text not null check (length(id) between 1 and 100),
  token text not null check (length(token) between 1 and 4096),
  system text not null check (system in ('android', 'ios')),
  at timestamptz not null default now(),
  primary key (member_id, id)
);
create index on app.devices (token);

create table app.left_members (
  member_id uuid primary key references app.members on delete cascade,
  name text not null
);

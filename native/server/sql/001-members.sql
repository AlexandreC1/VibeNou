create schema if not exists app;

create function app.me() returns uuid language sql stable parallel safe as
$$ select nullif(current_setting('app.me', true), '')::uuid $$;

create table app.members (
  id uuid primary key default gen_random_uuid(),
  email text not null check (email = lower(email) and length(email) between 3 and 254),
  password text not null,
  confirmed_at timestamptz,
  closed_at timestamptz,
  language text not null default 'ht' check (language in ('ht', 'fr', 'en')),
  born date check (born > '1900-01-01'),
  gender text check (gender in ('female', 'male')),
  seeking text check (seeking in ('female', 'male')),
  created_at timestamptz not null default now(),
  active_at timestamptz not null default now()
);

create unique index members_email on app.members (email) where closed_at is null;
create index on app.members (closed_at) where closed_at is not null;

create table app.sessions (
  token bytea primary key,
  member_id uuid not null references app.members on delete cascade,
  made_at timestamptz not null default now(),
  proved_at timestamptz not null default now(),
  seen_at timestamptz not null default now(),
  passed boolean not null
);
create index on app.sessions (member_id);
create index on app.sessions (seen_at);

create table app.codes (
  member_id uuid not null references app.members on delete cascade,
  kind text not null check (kind in ('confirm', 'reset')),
  hash bytea not null,
  wrong int not null default 0,
  until timestamptz not null,
  primary key (member_id, kind)
);

create table app.locks (
  member_id uuid primary key references app.members on delete cascade,
  is_on boolean not null default false,
  secret bytea not null,
  codes text[] not null default '{}',
  used bigint not null default 0,
  wrong int not null default 0,
  turns int not null default 0,
  until timestamptz
);

create table app.profiles (
  member_id uuid primary key references app.members on delete cascade,
  name text not null check (length(name) between 1 and 50),
  comes_from text not null default '' check (length(comes_from) <= 60),
  lives_in text not null default '' check (length(lives_in) <= 60),
  from_key text not null default '',
  lives_key text not null default '',
  interests text[] not null default '{}' check (cardinality(interests) <= 20),
  moments jsonb not null default '[]' check (jsonb_typeof(moments) = 'array' and jsonb_array_length(moments) <= 9),
  photo_hidden boolean not null default true,
  photo text,
  updated_at timestamptz not null default now()
);

create table app.met (
  member_id uuid not null references app.members on delete cascade,
  other_id uuid not null references app.members on delete cascade,
  day date not null,
  place smallint not null,
  primary key (member_id, other_id)
);
create index on app.met (member_id, day);
create index on app.met (other_id);

create table app.shown (
  member_id uuid not null references app.members on delete cascade,
  viewer_id uuid not null references app.members on delete cascade,
  at timestamptz not null default now(),
  primary key (member_id, viewer_id),
  check (member_id <> viewer_id)
);
create index on app.shown (viewer_id);

create table app.blocks (
  member_id uuid not null references app.members on delete cascade,
  other_id uuid not null references app.members on delete cascade,
  name text not null default '',
  reason text not null default '',
  at timestamptz not null default now(),
  primary key (member_id, other_id),
  check (member_id <> other_id)
);
create index on app.blocks (other_id);

create table app.jobs (
  id bigint generated always as identity primary key,
  kind text not null,
  data jsonb not null,
  tries int not null default 0,
  due_at timestamptz not null default now(),
  failed text
);
create index on app.jobs (due_at) where tries < 12;

create unlogged table app.counts (
  key text not null,
  slot timestamptz not null,
  n int not null,
  primary key (key, slot)
);
create index on app.counts (slot);

create index members_daily on app.members (gender, seeking, active_at desc)
  where confirmed_at is not null and closed_at is null and gender is not null;

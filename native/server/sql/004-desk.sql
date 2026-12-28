create function app.post(kind text, data jsonb, wait interval default '0') returns void language sql security definer set search_path = app, pg_temp as
$$ insert into app.jobs (kind, data, due_at) values (kind, data, now() + wait) $$;
revoke all on function app.post from public;
grant execute on function app.post to vibenou_api;

grant select, update, delete on app.jobs to vibenou_desk;
grant select, delete on app.devices, app.sessions, app.codes, app.counts to vibenou_desk;
grant select (a, b, closed_by) on app.rooms to vibenou_desk;
grant select (photo) on app.profiles to vibenou_desk;
create policy desk on app.jobs to vibenou_desk using (true) with check (true);
create policy desk on app.devices to vibenou_desk using (true);
create policy desk on app.sessions to vibenou_desk using (true);
create policy desk on app.codes to vibenou_desk using (true);
create policy desk on app.counts to vibenou_desk using (true);
create policy desk on app.rooms for select to vibenou_desk using (true);
create policy desk on app.profiles for select to vibenou_desk using (true);
grant execute on function app.forget to vibenou_desk;
create index on app.profiles (photo) where photo is not null;

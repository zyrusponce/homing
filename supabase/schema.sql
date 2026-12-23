-- Homing backend schema for Supabase (Postgres)
-- Paste this whole file into the Supabase SQL editor and run it once.
-- Raw phone numbers are never stored. Only SHA-256 phone hashes are kept.

create extension if not exists pgcrypto;

-- ---------------------------------------------------------------------------
-- Tables
-- ---------------------------------------------------------------------------

create table if not exists public.users (
    id uuid primary key references auth.users (id) on delete cascade,
    phone_hash text not null,
    fcm_token text,
    last_seen timestamptz not null default now(),
    created_at timestamptz not null default now()
);

create table if not exists public.messages (
    id uuid primary key default gen_random_uuid(),
    sender_id uuid not null references public.users (id) on delete cascade,
    recipient_phone_hash text not null,
    content text not null,
    status text not null default 'sent' check (status in ('sent', 'delivered', 'read')),
    created_at timestamptz not null default now()
);

-- ---------------------------------------------------------------------------
-- Indexes
-- ---------------------------------------------------------------------------

create unique index if not exists users_phone_hash_idx
    on public.users (phone_hash);

create index if not exists messages_recipient_phone_hash_idx
    on public.messages (recipient_phone_hash, created_at desc);

create index if not exists messages_sender_idx
    on public.messages (sender_id, created_at desc);

create index if not exists messages_created_at_idx
    on public.messages (created_at);

-- ---------------------------------------------------------------------------
-- Helper functions (security definer so RLS cannot hide the caller's own data)
-- ---------------------------------------------------------------------------

-- Phone hash of the signed-in user. Used by message RLS policies.
create or replace function public.my_phone_hash()
returns text
language sql
stable
security definer
set search_path = public
as $$
    select phone_hash from public.users where id = auth.uid();
$$;

-- Lets a client check if a number is on Homing and if that device is active.
-- Returns only two booleans, never the other user's row.
create or replace function public.contact_presence(target_phone_hash text)
returns table (registered boolean, online boolean)
language sql
stable
security definer
set search_path = public
as $$
    select
        (u.id is not null) as registered,
        coalesce(u.last_seen > now() - interval '2 minutes', false) as online
    from (select 1) as anchor
    left join public.users u on u.phone_hash = target_phone_hash;
$$;

-- Lets a recipient resolve the phone hash of the sender of a message they
-- received, so incoming and outgoing messages share one local thread key.
-- Only a participant of the message can resolve it.
create or replace function public.message_sender_phone_hash(target_message_id uuid)
returns text
language sql
stable
security definer
set search_path = public
as $$
    select u.phone_hash
    from public.messages m
    join public.users u on u.id = m.sender_id
    where m.id = target_message_id
      and (m.sender_id = auth.uid() or m.recipient_phone_hash = public.my_phone_hash());
$$;

revoke all on function public.my_phone_hash() from public;
revoke all on function public.contact_presence(text) from public;
revoke all on function public.message_sender_phone_hash(uuid) from public;
grant execute on function public.my_phone_hash() to authenticated, service_role;
grant execute on function public.contact_presence(text) to authenticated, service_role;
grant execute on function public.message_sender_phone_hash(uuid) to authenticated, service_role;

-- ---------------------------------------------------------------------------
-- Row Level Security
-- ---------------------------------------------------------------------------

alter table public.users enable row level security;
alter table public.messages enable row level security;

-- Start from a clean slate for the table privileges and policies.
revoke all on public.users from anon, authenticated;
revoke all on public.messages from anon, authenticated;

grant select, insert on public.users to authenticated;
grant update (fcm_token, last_seen) on public.users to authenticated;

grant select, insert on public.messages to authenticated;
grant update (status) on public.messages to authenticated;

drop policy if exists "users_select_own" on public.users;
drop policy if exists "users_insert_own" on public.users;
drop policy if exists "users_update_own" on public.users;
drop policy if exists "messages_insert_sender" on public.messages;
drop policy if exists "messages_select_participant" on public.messages;
drop policy if exists "messages_update_status_participant" on public.messages;

-- users: each user can read and create only their own row.
create policy "users_select_own"
    on public.users
    for select
    to authenticated
    using (id = auth.uid());

create policy "users_insert_own"
    on public.users
    for insert
    to authenticated
    with check (id = auth.uid());

-- users: each user can update only their own row, and only fcm_token / last_seen
-- are grantable update columns (see the column grant above).
create policy "users_update_own"
    on public.users
    for update
    to authenticated
    using (id = auth.uid())
    with check (id = auth.uid());

-- messages: a user can insert only as themselves.
create policy "messages_insert_sender"
    on public.messages
    for insert
    to authenticated
    with check (sender_id = auth.uid());

-- messages: a user can read a message only as its sender or its recipient.
create policy "messages_select_participant"
    on public.messages
    for select
    to authenticated
    using (
        sender_id = auth.uid()
        or recipient_phone_hash = public.my_phone_hash()
    );

-- messages: sender or recipient can change status only (column grant above).
create policy "messages_update_status_participant"
    on public.messages
    for update
    to authenticated
    using (
        sender_id = auth.uid()
        or recipient_phone_hash = public.my_phone_hash()
    )
    with check (
        sender_id = auth.uid()
        or recipient_phone_hash = public.my_phone_hash()
    );

-- ---------------------------------------------------------------------------
-- Realtime
-- ---------------------------------------------------------------------------

-- Full replica identity so UPDATE events carry the row data the status
-- updates need.
alter table public.messages replica identity full;

do $$
begin
    if not exists (
        select 1
        from pg_publication_tables
        where pubname = 'supabase_realtime'
          and schemaname = 'public'
          and tablename = 'messages'
    ) then
        alter publication supabase_realtime add table public.messages;
    end if;
end
$$;

-- ---------------------------------------------------------------------------
-- Cleanup for the free tier
-- ---------------------------------------------------------------------------

-- The phone keeps the full history in Room, so the server only needs messages
-- until they are delivered or read. Call this from pg_cron or a scheduled job.
create or replace function public.prune_delivered_messages(
    retention interval default interval '7 days'
)
returns integer
language plpgsql
security definer
set search_path = public
as $$
declare
    deleted integer;
begin
    delete from public.messages
    where status in ('delivered', 'read')
      and created_at < now() - retention;

    get diagnostics deleted = row_count;
    return deleted;
end;
$$;

revoke all on function public.prune_delivered_messages(interval) from public, anon, authenticated;
grant execute on function public.prune_delivered_messages(interval) to service_role;

-- Optional: run it nightly with pg_cron (enabled from Database > Extensions):
-- select cron.schedule(
--     'homing-prune-messages',
--     '17 3 * * *',
--     $$select public.prune_delivered_messages();$$
-- );

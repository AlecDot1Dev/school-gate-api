-- Staff who use the API. Passwords are stored only as one-way hashes ({bcrypt}...).
create table app_users (
    id            uuid primary key default gen_random_uuid(),
    school_id     uuid         references schools (id) on delete cascade,
    username      varchar(60)  not null unique,
    password_hash varchar(100) not null,
    role          varchar(10)  not null check (role in ('ADMIN', 'GUARD')),
    active        boolean      not null default true,
    created_at    timestamptz  not null default now()
);

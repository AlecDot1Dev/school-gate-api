-- Schools and their gates. Attendance settings live on the school row to keep the model small.
create table schools (
    id                    uuid primary key default gen_random_uuid(),
    name                  varchar(160) not null,
    timezone              varchar(60)  not null default 'Asia/Manila',
    in_from               time         not null default '05:30', -- scans from here count as arrivals
    out_from              time         not null default '11:30', -- scans from here count as departures
    late_after            time         not null default '07:45',
    repeat_window_minutes int          not null default 3 check (repeat_window_minutes between 1 and 60),
    created_at            timestamptz  not null default now(),
    check (in_from < out_from),
    check (late_after >= in_from)
);

-- A gate is a scanning point (a guard's phone or a kiosk) at one school.
create table gates (
    id         uuid primary key default gen_random_uuid(),
    school_id  uuid        not null references schools (id) on delete cascade,
    name       varchar(60) not null,
    active     boolean     not null default true,
    created_at timestamptz not null default now(),
    unique (school_id, name)
);

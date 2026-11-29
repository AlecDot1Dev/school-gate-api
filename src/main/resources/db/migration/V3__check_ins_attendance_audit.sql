-- Every scan at a gate. client_id is made by the scanning device, so a scan that is re-sent
-- after a dropped connection is stored once (idempotency).
create table check_ins (
    id          uuid primary key default gen_random_uuid(),
    school_id   uuid        not null references schools (id) on delete cascade,
    gate_id     uuid        not null references gates (id),
    student_id  uuid        not null references students (id) on delete cascade,
    client_id   uuid        not null,
    direction   varchar(3)  not null check (direction in ('IN', 'OUT')),
    outcome     varchar(10) not null check (outcome in ('ON_TIME', 'LATE', 'OUT', 'REPEAT')),
    scanned_at  timestamptz not null,
    local_date  date        not null, -- the school day, in the school's time zone
    received_at timestamptz not null default now(),
    unique (school_id, client_id)
);

create index check_ins_student_time_idx on check_ins (student_id, scanned_at desc);
create index check_ins_school_day_idx on check_ins (school_id, local_date);

-- One row per student per school day, kept up to date by each check-in.
create table attendance_records (
    id         uuid primary key default gen_random_uuid(),
    school_id  uuid        not null references schools (id) on delete cascade,
    student_id uuid        not null references students (id) on delete cascade,
    date       date        not null,
    status     varchar(10) not null check (status in ('PRESENT', 'LATE')),
    first_in   timestamptz not null,
    last_out   timestamptz,
    version    bigint      not null default 0,
    updated_at timestamptz not null default now(),
    unique (student_id, date)
);

create index attendance_school_date_idx on attendance_records (school_id, date);

-- Who did what, written by the audit aspect inside the same transaction as the change.
create table audit_log (
    id        bigint generated always as identity primary key,
    action    varchar(40)  not null,
    entity    varchar(40)  not null,
    entity_id varchar(64),
    details   varchar(500) not null default '',
    at        timestamptz  not null default now()
);

create index audit_log_at_idx on audit_log (at desc);

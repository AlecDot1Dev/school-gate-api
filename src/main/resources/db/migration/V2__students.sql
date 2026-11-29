-- Students. The QR code on the ID card holds only qr_token: 26 random Crockford base32 characters.
create table students (
    id             uuid primary key default gen_random_uuid(),
    school_id      uuid        not null references schools (id) on delete cascade,
    student_number varchar(40) not null,
    first_name     varchar(80) not null default '',
    last_name      varchar(80) not null,
    grade_level    varchar(40) not null,
    section        varchar(60) not null,
    qr_token       varchar(26) not null unique check (qr_token ~ '^[0-9A-HJKMNP-TV-Z]{26}$'),
    active         boolean     not null default true,
    created_at     timestamptz not null default now(),
    updated_at     timestamptz not null default now(),
    version        bigint      not null default 0, -- optimistic locking (JPA @Version)
    unique (school_id, student_number)
);

create index students_school_name_idx on students (school_id, last_name, first_name);

-- Demo data, loaded only with the "demo" profile. "R__" = repeatable: Flyway re-runs it when
-- this file changes. "on conflict do nothing" makes re-running safe. All names are made up.

insert into schools (id, name, timezone, in_from, out_from, late_after, repeat_window_minutes)
values ('11111111-1111-1111-1111-111111111111', 'Demo Elementary School', 'Asia/Manila',
        '05:30', '11:30', '07:45', 3)
on conflict (id) do nothing;

insert into gates (id, school_id, name)
values ('22222222-2222-2222-2222-222222222222', '11111111-1111-1111-1111-111111111111', 'Main gate')
on conflict (id) do nothing;

insert into students (school_id, student_number, first_name, last_name, grade_level, section, qr_token)
values ('11111111-1111-1111-1111-111111111111', 'S-001', 'Ana',    'Reyes',     'Grade 4', 'Sampaguita', 'SG000000000000000000000001'),
       ('11111111-1111-1111-1111-111111111111', 'S-002', 'Ben',    'Cruz',      'Grade 4', 'Sampaguita', 'SG000000000000000000000002'),
       ('11111111-1111-1111-1111-111111111111', 'S-003', 'Carla',  'Dizon',     'Grade 5', 'Rizal',      'SG000000000000000000000003'),
       ('11111111-1111-1111-1111-111111111111', 'S-004', 'Dante',  'Santos',    'Grade 5', 'Rizal',      'SG000000000000000000000004'),
       ('11111111-1111-1111-1111-111111111111', 'S-005', 'Elena',  'Villanueva','Grade 6', 'Mabini',     'SG000000000000000000000005')
on conflict (qr_token) do nothing;

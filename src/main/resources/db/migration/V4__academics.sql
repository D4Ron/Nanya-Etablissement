-- Academics module: subjects, programmes, timetable, attendance, lesson log, assessments, marks, decisions, preschool skills.
create table subjects (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    name varchar(255) not null, code varchar(255),
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone,
    constraint uk_subject unique (establishment_id, name)
);
create table curriculum_entries (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    level_id uuid not null references levels (id), subject_id uuid not null references subjects (id),
    coefficient numeric(4, 1), credits integer, weekly_hours numeric(4, 1), teaching_unit_id uuid,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone,
    constraint uk_curriculum unique (level_id, subject_id)
);
create table teaching_assignments (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    school_class_id uuid not null references school_classes (id), subject_id uuid not null references subjects (id),
    teacher_id uuid references staff_profiles (id), weekly_hours numeric(4, 1),
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone,
    constraint uk_assignment unique (school_class_id, subject_id)
);
create table timetable_slots (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    assignment_id uuid not null references teaching_assignments (id), room_id uuid references rooms (id),
    weekday integer not null, starts_at time not null, ends_at time not null,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);
create index ix_slots_day on timetable_slots (establishment_id, weekday);
create table lesson_logs (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    assignment_id uuid not null references teaching_assignments (id), taught_on date, title varchar(255) not null,
    content varchar(4000), homework varchar(2000), homework_due_on date, author_id uuid,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);
create table attendance_records (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    student_id uuid not null references students (id), school_class_id uuid not null references school_classes (id),
    slot_id uuid references timetable_slots (id), on_day date not null, status varchar(10), minutes_late integer,
    reason varchar(255), justified boolean not null default false, recorded_by uuid,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);
create index ix_attendance_day on attendance_records (establishment_id, on_day);
create index ix_attendance_student on attendance_records (student_id, on_day);
create table lecture_checks (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    slot_id uuid not null references timetable_slots (id), teacher_id uuid references staff_profiles (id),
    on_day date not null, status varchar(10), arrived_at time, recorded_by uuid,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone,
    constraint uk_lecture_check unique (slot_id, on_day)
);
create table assessments (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    assignment_id uuid not null references teaching_assignments (id), period_id uuid not null references academic_periods (id),
    title varchar(255) not null, type varchar(20), held_on date, max_score numeric(5, 2), weight numeric(4, 2),
    published_at timestamp(6) with time zone,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);
create table grades (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    assessment_id uuid not null references assessments (id), student_id uuid not null references students (id),
    score numeric(5, 2), absent boolean not null default false, comment varchar(255),
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone,
    constraint uk_grade unique (assessment_id, student_id)
);
create table year_decisions (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    enrolment_id uuid not null unique references enrolments (id), annual_average numeric(5, 2), class_rank integer,
    decision varchar(20), notes varchar(255), decided_by uuid,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);
create table skill_records (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    student_id uuid not null references students (id), period_id uuid not null references academic_periods (id),
    domain varchar(20), skill varchar(255) not null, level varchar(20), comment varchar(255), recorded_by uuid,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);
create table report_settings (
    id uuid primary key, establishment_id uuid not null unique references establishments (id),
    style varchar(20), show_rank boolean not null default true, ministry_line varchar(255), motto varchar(255),
    pass_mark numeric(4, 2),
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);

-- University (LMD): faculties and institutes, departments, programmes, teaching units, closed semester results.
create table faculties (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    name varchar(255) not null, code varchar(255), kind varchar(20), affiliated boolean not null default false,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);
create table departments (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    faculty_id uuid not null references faculties (id), name varchar(255) not null,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);
create table programmes (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    department_id uuid not null references departments (id), name varchar(255) not null, code varchar(255),
    track varchar(20), duration_years integer not null default 3, admission_requirement varchar(255),
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);
create table teaching_units (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    level_id uuid not null references levels (id), semester integer not null, code varchar(255) not null,
    name varchar(255) not null, credits integer not null, eliminatory_mark numeric(4, 2),
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);
create table semester_results (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    enrolment_id uuid not null references enrolments (id), period_id uuid not null references academic_periods (id),
    average numeric(5, 2), credits_earned integer not null, credits_total integer not null, validated boolean not null,
    units varchar(8000), closed_by uuid,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone,
    constraint uk_semester_result unique (enrolment_id, period_id)
);

-- Finance: fee schedule, invoices and instalments, payments, bank statements and slips. Online payments (core).
create table fee_items (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    academic_year_id uuid not null references academic_years (id), level_id uuid references levels (id), programme_id uuid,
    name varchar(255) not null, amount numeric(14, 2) not null, due_on date, mandatory boolean not null default true,
    decision_ref varchar(255),
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);
create table invoices (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    enrolment_id uuid not null unique references enrolments (id), student_id uuid not null references students (id),
    number varchar(32) not null, issued_on date, total numeric(14, 2) not null, paid numeric(14, 2) not null,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone,
    constraint uk_invoice unique (establishment_id, number)
);
create table invoice_lines (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    invoice_id uuid not null references invoices (id), fee_item_id uuid references fee_items (id),
    label varchar(255) not null, amount numeric(14, 2) not null, due_on date,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);
create table payments (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    invoice_id uuid not null references invoices (id), receipt_number varchar(32) not null, amount numeric(14, 2) not null,
    paid_on date, method varchar(20), reference varchar(255), payer_name varchar(255), received_by uuid,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone,
    constraint uk_receipt unique (establishment_id, receipt_number)
);
create index ix_payments_day on payments (establishment_id, paid_on);
create table bank_statement_lines (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    bank varchar(255) not null, booked_on date, reference varchar(255), reference_key varchar(255),
    amount numeric(14, 2) not null, description varchar(255), fingerprint varchar(64) not null,
    payment_id uuid references payments (id),
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone,
    constraint uk_statement_line unique (establishment_id, fingerprint)
);
create index ix_statement_key on bank_statement_lines (establishment_id, reference_key);
create table bank_slips (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    invoice_id uuid not null references invoices (id), bank varchar(255) not null, reference varchar(255) not null,
    reference_key varchar(255) not null, amount numeric(14, 2) not null, paid_on date, payer_name varchar(255),
    status varchar(10), issue varchar(255), payment_id uuid references payments (id), recorded_by uuid,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone,
    constraint uk_slip unique (establishment_id, bank, reference_key)
);
create table online_payments (
    id uuid primary key, establishment_id uuid, purpose varchar(20) not null, purpose_id uuid not null,
    account_id uuid, provider varchar(20) not null, provider_reference varchar(255), amount numeric(14, 2) not null,
    currency varchar(3) not null, phone varchar(255), status varchar(10), applied boolean not null default false,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone,
    constraint uk_online_payment unique (provider, provider_reference)
);

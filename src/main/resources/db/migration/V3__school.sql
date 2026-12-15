-- School module: structure, pupils, families, staff, admissions. Plus numbering and outbound messages (core).

create table document_sequences (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    type varchar(32) not null, seq_year integer not null, last_number bigint not null default 0,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone,
    constraint uk_document_sequence unique (establishment_id, type, seq_year)
);

create table outbound_messages (
    id uuid primary key, establishment_id uuid, channel varchar(10) not null, recipient varchar(20) not null,
    body varchar(1000) not null, kind varchar(255), status varchar(10) not null, provider_id varchar(255), error varchar(255),
    attempts integer not null default 0, sent_at timestamp(6) with time zone,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);
create index ix_outbound_status on outbound_messages (status, created_at);
create index ix_outbound_establishment on outbound_messages (establishment_id, created_at);

create table academic_years (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    name varchar(255) not null, starts_on date, ends_on date, is_current boolean not null default false,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone,
    constraint uk_year unique (establishment_id, name)
);

create table academic_periods (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    academic_year_id uuid not null references academic_years (id), type varchar(20), position integer not null,
    name varchar(255) not null, starts_on date, ends_on date,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone,
    constraint uk_period unique (academic_year_id, position)
);

create table cycles (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    type varchar(20) not null, name varchar(255) not null, period_type varchar(20), position integer not null default 0,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);

create table levels (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    cycle_id uuid not null references cycles (id), name varchar(255) not null, code varchar(255),
    position integer not null default 0, final_level boolean not null default false,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);

create table rooms (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    campus_id uuid not null references campuses (id), name varchar(255) not null, type varchar(20),
    capacity integer, bookable boolean not null default true,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);

create table school_classes (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    academic_year_id uuid not null references academic_years (id), level_id uuid not null references levels (id),
    campus_id uuid not null references campuses (id), room_id uuid references rooms (id), programme_id uuid,
    name varchar(255) not null, capacity integer,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone,
    constraint uk_class unique (academic_year_id, campus_id, name)
);

create table students (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    account_id uuid references accounts (id), matricule varchar(32) not null, first_name varchar(255) not null,
    last_name varchar(255) not null, gender varchar(1), birth_date date, birth_place varchar(255), nationality varchar(2),
    status varchar(20) not null, medical_notes varchar(2000), anonymized_at timestamp(6) with time zone,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone,
    constraint uk_matricule unique (establishment_id, matricule)
);
create index ix_students_name on students (establishment_id, last_name, first_name);

create table guardians (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    account_id uuid references accounts (id), first_name varchar(255) not null, last_name varchar(255) not null,
    phone varchar(20) not null, phone_alt varchar(255), email varchar(255), profession varchar(255), address varchar(255),
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);
create index ix_guardians_phone on guardians (establishment_id, phone);

create table student_guardians (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    student_id uuid not null references students (id), guardian_id uuid not null references guardians (id),
    relationship varchar(20), primary_contact boolean not null default false, payer boolean not null default false,
    can_pick_up boolean not null default true,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone,
    constraint uk_student_guardian unique (student_id, guardian_id)
);

create table authorized_pickups (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    student_id uuid not null references students (id), full_name varchar(255) not null, relationship varchar(255),
    phone varchar(255), id_document_type varchar(255), id_document_number varchar(255), valid_until date, verified_by uuid,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);

create table enrolments (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    student_id uuid not null references students (id), academic_year_id uuid not null references academic_years (id),
    school_class_id uuid not null references school_classes (id), type varchar(20), status varchar(20),
    enrolled_on date, notes varchar(255),
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone,
    constraint uk_enrolment unique (student_id, academic_year_id)
);
create index ix_enrolments_class on enrolments (school_class_id, status);

create table staff_profiles (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    account_id uuid not null references accounts (id), employee_number varchar(255), position varchar(20),
    contract_type varchar(20), qualification varchar(255), hired_on date, max_weekly_hours integer,
    availability varchar(255), active boolean not null default true,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone,
    constraint uk_staff unique (establishment_id, account_id)
);

create table required_documents (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    cycle_id uuid references cycles (id), name varchar(255) not null, mandatory boolean not null default true,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);

create table admission_applications (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    academic_year_id uuid not null references academic_years (id), level_id uuid not null references levels (id),
    programme_id uuid, reference varchar(32) not null, first_name varchar(255) not null, last_name varchar(255) not null,
    gender varchar(1), birth_date date, previous_school varchar(255), guardian_name varchar(255), guardian_phone varchar(255),
    guardian_email varchar(255), applicant_phone varchar(255), applicant_email varchar(255), status varchar(20),
    test_on date, test_score numeric(5, 2), notes varchar(2000), student_id uuid references students (id),
    online boolean not null default false,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone,
    constraint uk_admission unique (establishment_id, reference)
);

create table admission_documents (
    application_id uuid not null references admission_applications (id),
    document_id uuid not null references required_documents (id),
    primary key (application_id, document_id)
);

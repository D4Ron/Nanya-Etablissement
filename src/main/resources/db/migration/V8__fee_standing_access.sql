-- Fee standing (green / yellow / red) and what it may do to access; badges and scanners.

create table finance_settings (
    id uuid primary key, establishment_id uuid not null unique references establishments (id),
    -- An instalment due within this many days turns the pupil yellow.
    warning_days integer not null default 7,
    -- Days after the due date before an unpaid instalment turns the pupil red.
    grace_days integer not null default 0,
    -- Red pupils are refused at the gate (badge scan). Off by default: showing the colour never blocks anyone.
    block_access boolean not null default false,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);

-- A director's exemption: a red pupil is let in until this date (arrangement with the family...).
create table fee_waivers (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    student_id uuid not null references students (id), until_on date not null, reason varchar(255) not null,
    granted_by uuid,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);
create index ix_fee_waivers_student on fee_waivers (student_id, until_on);

-- Badge cards: the QR code holds a random code, never the matricule, so a badge cannot be forged
-- from public information. A lost badge is deactivated and a new code is issued.
create table badges (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    student_id uuid not null references students (id), code varchar(40) not null unique,
    active boolean not null default true, issued_on date not null,
    revoked_at timestamp(6) with time zone, revoke_reason varchar(255),
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);
create index ix_badges_student on badges (student_id);

-- Scanners at the gates (vision devices, turnstiles, phones): each has its own key, stored hashed.
create table access_devices (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    name varchar(255) not null, location varchar(255), key_hash varchar(64) not null unique,
    active boolean not null default true, last_seen_at timestamp(6) with time zone,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);

-- Every scan, allowed or not.
create table access_events (
    id uuid primary key, establishment_id uuid not null references establishments (id),
    scanned_at timestamp(6) with time zone not null, code varchar(64),
    badge_id uuid references badges (id), student_id uuid references students (id),
    device_id uuid references access_devices (id), scanned_by uuid,
    decision varchar(10) not null, standing varchar(10), message varchar(255),
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);
create index ix_access_events_time on access_events (establishment_id, scanned_at);

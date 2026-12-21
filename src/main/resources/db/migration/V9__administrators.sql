-- Administrators: between the super administrator (every establishment, everything) and the
-- school roles. An administrator works in a chosen set of establishments (or all of them,
-- including those created later) and only in chosen areas (finance, enrolment...).

create table admin_grants (
    id uuid primary key,
    account_id uuid not null unique references accounts (id),
    -- true: every establishment of the group, present and future.
    all_establishments boolean not null default false,
    note varchar(200),
    granted_by uuid,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);

create table admin_grant_domains (
    grant_id uuid not null references admin_grants (id) on delete cascade,
    domain varchar(30) not null,
    primary key (grant_id, domain)
);

create table admin_grant_establishments (
    grant_id uuid not null references admin_grants (id) on delete cascade,
    establishment_id uuid not null references establishments (id),
    primary key (grant_id, establishment_id)
);

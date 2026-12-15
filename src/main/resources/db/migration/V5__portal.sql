-- Family sign-up codes (sent by SMS).
create table signup_codes (
    id uuid primary key, phone varchar(20) not null, code_hash varchar(255) not null, attempts integer not null default 0,
    expires_at timestamp(6) with time zone, used_at timestamp(6) with time zone,
    created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone
);
create index ix_signup_phone on signup_codes (phone, created_at);

-- Roles on the platform itself (NECE content editors, partner universities, support, recruiters).
create table account_platform_roles (
    account_id uuid not null references accounts (id),
    role varchar(30) not null,
    primary key (account_id, role)
);

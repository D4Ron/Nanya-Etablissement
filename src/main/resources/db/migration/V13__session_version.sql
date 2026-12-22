-- Devices stay signed in for weeks so the application opens offline. Each token carries this number;
-- changing or resetting the password raises it, which signs every other device out.
alter table accounts add column session_version integer not null default 0;

-- In-app notifications (the bell) and teacher marking of free answers.
create table inbox_items (id uuid not null, created_at timestamp(6) with time zone not null, updated_at timestamp(6) with time zone, account_id uuid not null, type varchar(30) not null, title varchar(255) not null, message varchar(2000), link varchar(255), establishment_id uuid, read_at timestamp(6) with time zone, primary key (id));
create index idx_inbox_account on inbox_items (account_id, read_at);

alter table attempts add column awaiting_grading boolean default false not null;
alter table attempts add column open_answers varchar(20000);
alter table attempts add column feedback varchar(2000);
alter table attempts add column graded_at timestamp(6) with time zone;
alter table attempts add column graded_by uuid;
create index idx_attempts_to_grade on attempts (quiz_id, awaiting_grading);

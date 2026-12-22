-- An administrator is attached to exactly one establishment. Those who had several keep the first
-- active one by name; a super administrator can move them afterwards (Administrateurs, Modifier).
alter table admin_grants add column establishment_id uuid references establishments (id);

update admin_grants set establishment_id = (
    select e.id from admin_grant_establishments x join establishments e on e.id = x.establishment_id
    where x.grant_id = admin_grants.id
    order by case when e.active then 0 else 1 end, e.name, e.id
    limit 1);

-- A grant attached to no establishment gave access to nothing.
delete from admin_grants where establishment_id is null;

alter table admin_grants alter column establishment_id set not null;
create index idx_admin_grants_establishment on admin_grants (establishment_id);
drop table admin_grant_establishments;

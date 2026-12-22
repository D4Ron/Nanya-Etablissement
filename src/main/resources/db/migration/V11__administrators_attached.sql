-- Only super administrators cover the whole group, and they are attached to no establishment.
-- An administrator is always attached to named establishments: those who had "all of them,
-- including future ones" keep every establishment that exists today.
insert into admin_grant_establishments (grant_id, establishment_id)
select g.id, e.id from admin_grants g cross join establishments e
where g.all_establishments = true
  and not exists (select 1 from admin_grant_establishments x where x.grant_id = g.id and x.establishment_id = e.id);

alter table admin_grants drop column all_establishments;

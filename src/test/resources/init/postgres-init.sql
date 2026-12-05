create schema payment;
create schema shedlock;

create role test_role;

grant connect on database test to test_role;
grant usage, create on schema payment to test_role;
grant usage, create on schema shedlock to test_role;

grant test_role to test;
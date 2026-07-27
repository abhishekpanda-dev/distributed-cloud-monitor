alter table monitored_servers add column active boolean not null default true;
alter table monitored_servers add column deregistered_at timestamptz;
alter table monitored_servers drop constraint uq_monitored_servers_hostname;
create unique index uq_active_monitored_servers_hostname
    on monitored_servers (hostname) where active;
alter table monitored_servers add constraint ck_monitored_servers_deregistration
    check ((active and deregistered_at is null) or (not active and deregistered_at is not null));
create index idx_monitored_servers_active_status on monitored_servers (active, status);

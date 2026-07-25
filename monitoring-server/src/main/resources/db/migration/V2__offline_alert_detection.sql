alter table alerts drop constraint ck_alerts_type;
alter table alerts add constraint ck_alerts_type check (
    type in (
        'HIGH_CPU',
        'HIGH_MEMORY',
        'DISK_ALMOST_FULL',
        'SERVER_DOWN',
        'SERVER_OFFLINE'
    )
);

alter table alerts drop constraint ck_alerts_severity;
alter table alerts add constraint ck_alerts_severity
    check (severity in ('INFO', 'WARNING', 'CRITICAL'));

alter table alerts drop constraint ck_alerts_status;
alter table alerts add constraint ck_alerts_status
    check (status in ('OPEN', 'ACTIVE', 'RESOLVED'));

alter table alerts drop constraint ck_alerts_resolution_state;
alter table alerts add constraint ck_alerts_resolution_state check (
    (status in ('OPEN', 'ACTIVE') and resolved_at is null)
    or (status = 'RESOLVED' and resolved_at is not null)
);

drop index uq_alerts_open_server_type;
create unique index uq_alerts_active_server_type
    on alerts (server_id, type)
    where status in ('OPEN', 'ACTIVE');

create index idx_alerts_status_created_at
    on alerts (status, created_at desc);

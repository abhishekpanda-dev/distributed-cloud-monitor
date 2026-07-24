create table monitored_servers (
    id uuid primary key,
    hostname text not null,
    ip_address text not null,
    os_name text not null,
    registered_at timestamptz not null,
    last_heartbeat_at timestamptz,
    status text not null,
    agent_key_hash text not null,
    constraint uq_monitored_servers_hostname unique (hostname),
    constraint ck_monitored_servers_hostname_not_blank check (btrim(hostname) <> ''),
    constraint ck_monitored_servers_ip_address_not_blank check (btrim(ip_address) <> ''),
    constraint ck_monitored_servers_os_name_not_blank check (btrim(os_name) <> ''),
    constraint ck_monitored_servers_agent_key_hash_not_blank check (btrim(agent_key_hash) <> ''),
    constraint ck_monitored_servers_status check (status in ('UP', 'DOWN'))
);

create table heartbeats (
    id uuid primary key,
    server_id uuid not null,
    cpu_usage double precision not null,
    memory_usage double precision not null,
    disk_usage double precision not null,
    recorded_at timestamptz not null,
    received_at timestamptz not null,
    constraint fk_heartbeats_server
        foreign key (server_id) references monitored_servers (id) on delete restrict,
    constraint ck_heartbeats_cpu_usage check (cpu_usage between 0 and 100),
    constraint ck_heartbeats_memory_usage check (memory_usage between 0 and 100),
    constraint ck_heartbeats_disk_usage check (disk_usage between 0 and 100)
);

create table alerts (
    id uuid primary key,
    server_id uuid not null,
    type text not null,
    severity text not null,
    message text not null,
    status text not null,
    created_at timestamptz not null,
    resolved_at timestamptz,
    constraint fk_alerts_server
        foreign key (server_id) references monitored_servers (id) on delete restrict,
    constraint ck_alerts_type
        check (type in ('HIGH_CPU', 'HIGH_MEMORY', 'DISK_ALMOST_FULL', 'SERVER_DOWN')),
    constraint ck_alerts_severity check (severity in ('WARNING', 'CRITICAL')),
    constraint ck_alerts_status check (status in ('OPEN', 'RESOLVED')),
    constraint ck_alerts_message_not_blank check (btrim(message) <> ''),
    constraint ck_alerts_resolution_state check (
        (status = 'OPEN' and resolved_at is null)
        or (status = 'RESOLVED' and resolved_at is not null)
    ),
    constraint ck_alerts_resolution_time check (
        resolved_at is null or resolved_at >= created_at
    )
);

create index idx_monitored_servers_status_last_heartbeat
    on monitored_servers (status, last_heartbeat_at);

create index idx_heartbeats_server_recorded_at
    on heartbeats (server_id, recorded_at desc);

create index idx_alerts_server_status_created_at
    on alerts (server_id, status, created_at desc);

create unique index uq_alerts_open_server_type
    on alerts (server_id, type)
    where status = 'OPEN';

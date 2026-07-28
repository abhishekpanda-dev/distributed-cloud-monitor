#!/bin/sh
set -eu

hash_key() {
  printf '%s' "$1" | sha256sum | cut -d' ' -f1
}

key_hash_1="$(hash_key "$AGENT_1_API_KEY")"
key_hash_2="$(hash_key "$AGENT_2_API_KEY")"
key_hash_3="$(hash_key "$AGENT_3_API_KEY")"

psql -v ON_ERROR_STOP=1 \
  -v hash1="$key_hash_1" \
  -v hash2="$key_hash_2" \
  -v hash3="$key_hash_3" <<'SQL'
INSERT INTO monitored_servers
  (id, hostname, ip_address, os_name, registered_at, status, agent_key_hash, active)
VALUES
  ('10000000-0000-0000-0000-000000000001', 'monitor-node-01', '172.20.0.11', 'Linux container', now(), 'DOWN', :'hash1', true),
  ('10000000-0000-0000-0000-000000000002', 'monitor-node-02', '172.20.0.12', 'Linux container', now(), 'DOWN', :'hash2', true),
  ('10000000-0000-0000-0000-000000000003', 'monitor-node-03', '172.20.0.13', 'Linux container', now(), 'DOWN', :'hash3', true)
ON CONFLICT (id) DO UPDATE
SET agent_key_hash = EXCLUDED.agent_key_hash,
    active = true,
    deregistered_at = NULL;
SQL

echo "Development agent identities are ready."

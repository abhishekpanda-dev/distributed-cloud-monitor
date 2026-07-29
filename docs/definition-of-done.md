# Milestone 14 definition-of-done review

Review date: 2026-07-30

## Status meanings

- **PASS**: present and verified by source inspection, an automated command, or
  both.
- **FAIL**: missing or a verification command failed.
- **NOT TESTED**: implemented or configured, but the relevant end-to-end/runtime
  verification was not performed in this review.

The repository contains no separate Milestone 14 specification. Accordingly,
the explicit Milestone 14 request is the authoritative definition of done.
The second table audits the capabilities delivered by earlier milestone commits
so that “complete project” is assessed without inventing hidden requirements.

## Milestone 14 requirements

| Status | Requirement | Evidence |
|---|---|---|
| PASS | GitHub Actions runs backend tests | `.github/workflows/ci.yml`, `backend-tests` job |
| PASS | GitHub Actions runs frontend tests | `.github/workflows/ci.yml`, `frontend-tests` job |
| PASS | GitHub Actions builds backend and frontend | `.github/workflows/ci.yml`, `builds` job |
| PASS | GitHub Actions builds all Docker images | `docker-images` matrix validates server, agent, and dashboard without publishing |
| PASS | Complete README | Root `README.md` is the operator/developer entry point |
| PASS | Architecture documentation | README architecture narrative and component/data-flow coverage |
| PASS | Mermaid architecture diagram | README `flowchart` diagram |
| PASS | Setup and exact clean-machine startup | README prerequisites, clean-machine, and source setup sections |
| PASS | Environment-variable documentation | README table covers Compose, server, agent, dashboard, and observability variables |
| PASS | API examples | Registration, heartbeat, login, and authenticated request examples |
| PASS | Agent configuration | Required variables, credential lifecycle, timing, and retry behavior documented |
| PASS | Docker documentation | Image, Compose, health, volume, secret, and teardown behavior documented |
| PASS | Testing documentation | Exact Maven/npm/build commands and Testcontainers prerequisite documented |
| PASS | Redis documentation | Key, TTL, fallback, resilience, and source-of-truth semantics documented |
| PASS | Failure-detection documentation | Schedule, threshold, reference time, status, alert, and recovery documented |
| PASS | WebSocket documentation | Endpoint, STOMP auth, topics, reconnect, replay limitation, and commit semantics documented |
| PASS | JWT documentation | Login, bearer use, validation, separation from agent keys, and production limitations documented |
| PASS | Alert-strategy documentation | Extension point, thresholds, boundaries, severity, deduplication, and resolution documented |
| PASS | Prometheus and Grafana documentation | Scrape path, metrics, provisioning, URLs, and exposure warning documented |
| PASS | Troubleshooting guide | Dependency, auth, agent, realtime, Redis, observability, ports, and migration cases covered |
| PASS | Interview discussion points | Architecture, correctness, security, testing, observability, and scaling topics included |
| NOT TESTED | GitHub-hosted workflow execution | Workflow is locally inspected; only GitHub can execute the hosted runners |
| NOT TESTED | Clean-machine Compose startup | Exact procedure is documented; a destructive clean-volume rehearsal was not performed |

## Complete-project capability audit

| Status | Capability / quality gate | Evidence |
|---|---|---|
| PASS | Maven multi-module Java 21 project | Root POM includes common, server, and agent; Java 21 property |
| PASS | PostgreSQL schema under Flyway | V1–V3 migrations; Hibernate `ddl-auto: validate` |
| PASS | UTC persistence semantics | `timestamptz`, JDBC/Hibernate/PostgreSQL UTC configuration |
| PASS | Agent registration returns a one-time raw API key | Registration service/controller and integration tests |
| PASS | Stored agent credential is hashed | BCrypt credential service and unit test |
| PASS | Authenticated heartbeat validates server/key/identity | Ingestion service plus integration tests |
| PASS | Metrics constrained to 0–100 | Bean validation and database check constraints |
| PASS | Heartbeats and liveness receipt time persist | Heartbeat repository/domain and ingestion integration tests |
| PASS | Agent gathers and sends host metrics resiliently | OSHI collector, HTTP client, configuration/payload tests |
| PASS | Offline detection and recovery lifecycle | Scheduled service and `OfflineAlertLifecycleIntegrationTest` |
| PASS | Metric alert strategies and exact boundaries | Three rules and `MetricAlertRuleBoundaryTest` |
| PASS | Duplicate active alerts prevented | Partial unique database index and alert lifecycle service |
| PASS | Redis latest-metrics cache degrades to PostgreSQL | Cache/service behavior and `LatestMetricsServiceTest` |
| PASS | Management APIs support paging/filtering/history | Controllers and `Milestone8ApiIntegrationTest` |
| PASS | Deregistration is soft and retains history | V3 migration and server-management tests |
| PASS | Realtime heartbeat, alert, and status events | Publisher, three topics, and `WebSocketIntegrationTest` |
| PASS | REST management endpoints require JWT | Security configuration and `SecurityIntegrationTest` |
| PASS | STOMP CONNECT requires a valid JWT | Channel interceptor and `WebSocketIntegrationTest` |
| PASS | React dashboard supports authenticated monitoring | Auth context, API client, dashboard components/tests |
| PASS | Server, agent, and dashboard Dockerfiles exist | Three multi-stage Dockerfiles with unprivileged runtimes |
| PASS | Compose includes database, cache, application, agents, dashboard, and observability | `docker-compose.yml` with health/dependency checks |
| PASS | Prometheus scrape and Grafana provisioning exist | Infrastructure configuration and dashboard JSON |
| PASS | Application metrics have bounded tags | `MonitoringMetrics` counters, timer, gauges, enum tags |
| PASS | Compose model parses successfully | `docker compose config --quiet` completed successfully |
| FAIL | Locked frontend dependency audit is clean | `npm ci` reported 7 vulnerabilities: 3 moderate, 3 high, and 1 critical; forced/breaking upgrades were not applied |
| NOT TESTED | Full browser login/dashboard/realtime flow | No browser end-to-end run was performed for this audit |
| NOT TESTED | Live Redis outage and recovery under Compose | Fallback is covered by service tests, not a live fault injection |
| NOT TESTED | Live offline/recovery timing under Compose | Integration lifecycle is tested with controlled time, not wall-clock Compose |
| NOT TESTED | Prometheus scrape and Grafana dashboard rendering | Configuration was inspected; live UI validation was not performed |
| NOT TESTED | Production security, load, retention, backup, and restore | Outside this milestone and no production environment was supplied |

## Final command results

This section must reflect the final fresh verification run and must not be
interpreted from the existence of tests alone.

| Status | Command | Result |
|---|---|---|
| FAIL | `mvn clean test` | 22 server tests started: 14 passed and 8 integration classes errored because no Docker daemon was available; agent module was consequently skipped; 0 assertion failures |
| PASS | `mvn -pl monitoring-agent test` | Separate follow-up run passed all 5 agent tests |
| PASS | `npm test` in `monitoring-dashboard` | 2 files and all 6 tests passed |
| PASS | `mvn package -DskipTests` | Reactor built common, server, and agent successfully |
| PASS | `npm run build` in `monitoring-dashboard` | TypeScript and Vite production build succeeded; Vite warned that the 623.14 kB JS chunk exceeds 500 kB |
| NOT TESTED | Three local Docker image builds | Docker client is installed, but the Docker Desktop Linux daemon is not running; CI contains the required three-image matrix |

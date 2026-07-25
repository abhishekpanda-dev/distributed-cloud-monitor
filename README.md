# Monitoring Platform

A production-style distributed infrastructure monitoring platform. Milestone 0
provides the Maven multi-module foundation, a minimal Spring Boot server, and
local PostgreSQL and Redis infrastructure.

## Requirements

- JDK 21
- Maven 3.9 or newer
- Docker Desktop with Docker Compose v2
- PowerShell, Bash, or another terminal

Verify the tools:

```shell
java -version
mvn -version
docker --version
docker compose version
```

## Repository structure

```text
monitoring-platform/
├── pom.xml
├── monitoring-common/
├── monitoring-server/
├── monitoring-agent/
├── monitoring-dashboard/
├── infrastructure/
│   ├── prometheus/
│   └── grafana/
├── docker-compose.yml
├── .env.example
├── .github/workflows/
├── docs/
└── README.md
```

`monitoring-common` and `monitoring-agent` are empty Java modules in this
milestone. Dashboard, observability, CI, and detailed documentation directories
are reserved for their later milestones.

## Compile and test

From the repository root:

```shell
mvn clean test
```

Expected result: Maven builds all three Java modules and reports `BUILD SUCCESS`.
The server module runs one MockMvc test for `GET /health`.

## Run the server

```shell
mvn -pl monitoring-server spring-boot:run
```

Then request the health endpoint:

```shell
curl http://localhost:8080/health
```

Expected response:

```json
{"status":"UP"}
```

Stop the server with `Ctrl+C`.

## Start PostgreSQL and Redis

Create a local environment file before starting the containers:

```powershell
Copy-Item .env.example .env
```

On Bash-compatible shells, use `cp .env.example .env`.

Change the example password in `.env`, then run:

```shell
docker compose up -d
docker compose ps
```

Expected result: `postgres` and `redis` become healthy. Stop them with:

```shell
docker compose down
```

Add `-v` only when you intentionally want to delete the local database and Redis
volumes.

## Milestone 0 scope

The `/health` endpoint confirms that the Spring application has started and can
serve HTTP requests. It deliberately does not check PostgreSQL or Redis yet,
because the server is not connected to those services in this milestone.

Starting with this small endpoint validates the project structure, dependency
resolution, application startup, JSON serialization, routing, and test setup
before domain and infrastructure complexity is introduced.

## Agent heartbeat API

Registered agents submit heartbeats to:

```http
POST /api/v1/agents/{serverId}/heartbeats
X-Agent-Key: <agent-api-key>
Content-Type: application/json
```

```json
{
  "hostname": "server-1",
  "osName": "Linux",
  "cpuUsage": 41.5,
  "memoryUsage": 72.0,
  "diskUsage": 31.2,
  "recordedAt": "2026-07-24T10:00:00Z"
}
```

`X-Agent-Key` is the raw key returned once by agent registration. Missing,
invalid, or another server's key returns HTTP `401`. The server records its own
UTC receipt time for liveness; the agent-provided `recordedAt` is historical
measurement time only.

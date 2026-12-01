# Architecture

Doc status: Hand-maintained
Owner domain: Architecture / Governance
Automation: none
Last reviewed: 2026-10-29

## Purpose

This document describes AutoMig's current system shape and service ownership boundaries. It is hand-maintained architecture context, not an executable runtime baseline.

Use [Runtime Baseline](runtime-baseline.md) for the local smoke-verified product baseline and [Routing](routing.md) for source-verified public route contracts.

## System Shape

![AutoMig system architecture](../diagrams/system-architecture.svg)

Diagram source: [system-architecture.dot](../diagrams/system-architecture.dot).

## Communication Protocols

| Link | Protocol | Runtime source | Notes |
| --- | --- | --- | --- |
| Browser -> Traefik | HTTPS | Root compose Traefik ports `80`, `443` | Public TLS terminates at Traefik. Local compose uses self-signed TLS. |
| Browser -> Data API realtime | Socket.IO over HTTPS/WebSocket | Public path `/api/v2/data/message` | Used for live frontend updates from the Data API surface. |
| Traefik -> web | HTTP inside Docker network | `web` service load balancer port `80` | Web serves the built SPA and owns login UX under `/app/`. |
| Traefik -> auth | HTTP inside Docker network | `auth` service load balancer port `8000` | Traefik strips `/api/auth` before forwarding. |
| Traefik -> api | HTTP inside Docker network | `api` service load balancer port `3000` | Traefik strips `/api/v2/data`; route is protected by `oauth@file`. |
| Traefik -> core | HTTP inside Docker network | `core` service load balancer port `8000` | Traefik strips `/api/v2/core`; route is protected by `oauth@file`. |
| Traefik -> auth validation | HTTP forwardAuth | `http://auth:8000/token/validate` | Gateway-level bearer validation for protected public APIs. |
| core / core-worker -> api | HTTP REST | `DATA_SERVICE_URL=http://api:3000` | Core reports execution state and reads Data API-owned business data through service APIs. |
| core-worker -> core | HTTP REST | `CORE_SERVICE_URL=http://core:8000` | Worker reads script and config template content, and resolves device one-time passwords and NSO endpoint credentials through Core internal routes with the internal service token. |
| api -> MongoDB | MongoDB wire protocol | `MONGO_HOST=mongodb`, `MONGO_PORT=27017` | MongoDB is owned by the Data API service. |
| api -> PostgreSQL | PostgreSQL wire protocol | `CORE_DATABASE_URL=postgresql://...@postgres:5432/automig_core` | Data API reads Core-owned config-store tables for runtime configuration. |
| api -> Redis | Redis pub/sub | `REDIS_HOST=redis`, `REDIS_PORT=6379` | Used only by the Socket.IO Redis adapter (channel key `data-change-channel`). The Data API does not use Redis for queues or storage. |
| api -> core-worker traces | Read-only bind mount | `TRACE_LOG_ROOT=/trace-logs` | Data API exposes stored Action-step CLI traces without write access to Worker logs. |
| core / core-worker -> Redis | Redis + RQ protocol | `REDIS_HOST=redis`, `REDIS_PORT=6379` | RQ queues are `default`, `cr-operation`, and `device-operation`, plus the `execution-throttle-hold` queue. Core also keeps transient state in Redis: action submissions, Action step schedules, device one-time passwords, and the execution-throttle snapshot. Core and Worker use Redis-backed job locks. |
| core -> PostgreSQL | PostgreSQL wire protocol | `DATABASE_URL=postgresql+asyncpg://...@postgres:5432/automig_core` | Core scripts, templates, config-store tables, and execution/config state. |
| auth -> PostgreSQL | PostgreSQL wire protocol | `AUTH_DATABASE_URL=postgresql+asyncpg://...@postgres:5432/automig_auth` | Auth users, roles, permissions, API clients, refresh sessions, and TACACS+ settings. |
| auth -> TACACS+ server | TACACS+ over TCP | Saved TACACS+ settings; `AUTH_TACACS_*` seeds the first saved settings | External. Used for login only when TACACS+ is enabled. |
| core-worker -> network devices | SSH | Device connection info from the Data API | External. Netmiko sessions opened by `script-libs`. |
| core-worker -> Cisco NSO | HTTPS RESTCONF | NSO endpoints registered in Core | External. Used by scripts through `script-libs/base/nso.py`. Core stores NSO endpoints but does not call NSO itself. |

## Service Ownership

| Service | Location | Runtime | Owns |
| --- | --- | --- | --- |
| `web` | `apps/web` | React + Vite | Browser UX, login/session UI, protected client routing, page composition, frontend API usage. |
| `api` | `apps/api` | NestJS | MongoDB-backed business data, Data API contracts, reports/files/actions/change-management APIs, Socket.IO events, and Core config-store reads. |
| `core` | `apps/core` | FastAPI | Core execution/config APIs, PostgreSQL state, Redis/RQ job APIs, scripts/config templates, Action step schedules, execution throttle, device one-time passwords, NSO endpoint registry. |
| `core-worker` | `apps/worker` | Python RQ | Queued execution work from `default`, `cr-operation`, and `device-operation`; jobs are submitted by Core. Opens SSH sessions to network devices and RESTCONF sessions to Cisco NSO. |
| `auth` | `apps/auth` | FastAPI | Users, roles, permissions, RS256 JWT issuing, refresh sessions, JWKS, token validation, TACACS+ login settings. |
| `traefik` | root compose/config | Traefik | TLS termination, path routing, prefix stripping, gateway auth middleware. |
| `redis` | root compose | Redis | Queue broker, pub/sub, transient operational coordination. |
| `mongodb` | root compose | MongoDB | Business data persistence for the Data API service. |

## Boundary Rules

- `/app/` stays outside gateway forward-auth so the frontend can render login and recover sessions.
- Public API traffic under `/api/v2/data` and `/api/v2/core` is gateway-protected.
- The Auth service is publicly exposed under `/api/auth`; Traefik strips that prefix before forwarding.
- The Data API owns MongoDB business data. Core and Auth do not write Data API collections directly.
- Core Worker owns device trace creation. Data API receives a read-only mount of the trace subtree and exposes only Action-step trace reads through authenticated routes.
- Core owns execution/config state and RQ job lifecycle. Data API reads Core config-store tables directly for runtime configuration, but Core API remains the only config-store write path. Data API does not enqueue Core jobs except through Core APIs.
- Auth owns identity, token, session, and permission state. The gateway validates public user sessions with Auth `/token/validate`; Data/Core should locally verify JWTs with configured public key material only when they need caller context.
- Service-to-service privileged calls use the internal service token headers and stay separate from user bearer-token authentication.
- Runtime path contracts are environment-neutral. Hostnames change by environment; public paths should not drift without a routing update and, when durable, an ADR.

## Related Docs

- [Service Catalog](../catalog.md)
- [Runtime Baseline](runtime-baseline.md)
- [Routing](routing.md)
- [Environment URL Model](environments.md)
- [Architecture Decisions](../adrs/README.md)
- Service details live under `apps/<service>/docs/`.

## Review Sources

This hand-maintained architecture summary was reviewed against:

- `docker-compose.yml`
- `config/traefik/conf.d/traefik_dynamic.yml`
- `apps/web/vite.config.ts`
- `apps/api/src/socket/socket.gateway.ts`
- `apps/worker/app/engine/service/client/core_service_http_client.py`
- `apps/core/app/services/jobs/execution_throttle.py`
- `apps/auth/app/services/tacacs.py`
- `script-libs/base/nso.py`
- `apps/web/src/router/index.tsx`
- `apps/web/src/utils/env.ts`
- `apps/api/src/main.ts`
- `apps/api/src/socket/socket.gateway.ts`
- `apps/auth/app/api/auth.py`
- `apps/auth/app/api/metadata.py`
- `apps/core/app/api/health.py`

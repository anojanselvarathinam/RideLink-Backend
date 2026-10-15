# RideLink — Backend

[![CI](https://github.com/anojanselvarathinam/RideLink-Backend/actions/workflows/ci.yml/badge.svg)](https://github.com/anojanselvarathinam/RideLink-Backend/actions/workflows/ci.yml)

RideLink is a ride-hailing platform built as **four Spring Boot microservices**
with MongoDB (one database per service), JWT authentication with role-based
access control, and synchronous REST communication between services. This
repository is the backend submission for IT3130 (Software Engineering Project).

## Architecture

| Service | Port | Database | Owner | Branch |
|---|---|---|---|---|
| Account Service (identity, JWT issuer) | 8081 | `ridelink_account_db` | S. Anojan | `account-service` |
| Ride Management Service (ride lifecycle) | 8082 | `ridelink_ride_db` | R. Rakulan | `feature/ride-management-service` |
| Fare & Payment Service (fares, payments, receipts) | 8080 | `ridelink_fare_payment_db` | S. Hithurshan | `fare-payment-service` |
| Driver & Vehicle Service (drivers, vehicles, location) | 8083 | `driver_db` | G. Sujany | `driver-vehicle-service` |

All work is integrated on **`develop`**; the release branch is **`main`**.

```text
                 ┌──────────────────────┐
   register /    │  Account :8081       │   JWT issuer (HS256)
   login    ────▶│  ridelink_account_db │────────────┐
                 └──────────────────────┘            │ Bearer token
                                                     ▼
┌──────────────┐  finalize: GET /rides/{id}  ┌───────────────────┐
│ Ride :8082   │◀────────────────────────────│ Fare & Payment    │
│ ridelink_ride│   (actual distance, token   │ :8080             │
│ _db          │    propagated)              │ ridelink_fare_    │
└──────┬───────┘                            │ payment_db        │
       │ assign-driver: GET /drivers/{id     └───────────────────┘
       │ (exists + ONLINE, token propagated)
       ▼
┌──────────────┐
│ Driver :8083 │  availability / location / vehicle
│ driver_db    │
└──────────────┘
```

The two demonstrated inter-service interactions:

1. **Fare → Ride Management** — `GET /rides/{rideId}` during fare finalize to
   fetch the completed ride's actual distance (caller's JWT propagated;
   fails open to the estimated distance if the service is unreachable).
2. **Ride → Driver & Vehicle** — `GET /api/drivers/{driverId}` during
   `PATCH /api/rides/{rideId}/assign-driver` to verify the candidate driver
   exists and is ONLINE (caller's JWT propagated; a known-OFFLINE driver is
   rejected with 409 `DRIVER_NOT_AVAILABLE`, an unknown driverId with 404
   `DRIVER_NOT_FOUND`, and an unreachable driver service fails open to
   assignment with a logged warning).

Additionally, every service validates the JWT issued by Account Service at
request time (shared secret).

## Technology Stack

- Java 21, Spring Boot 4.1.1, Spring Security 7, Spring Data MongoDB
- Maven (wrappers included), Springdoc OpenAPI (Swagger UI)
- MongoDB Community Edition 8
- JUnit 5 + Mockito (unit tests), GitHub Actions (CI), Newman (Postman CLI runs)

## Prerequisites

- Java 21 (e.g. Temurin 21)
- Maven 3.9+ (or use each service's `mvnw.cmd` wrapper)
- MongoDB running on `localhost:27017`
- Optional for CLI verification: Node.js + `npx newman`

## Configuration & Secrets

**No secrets are committed to this repository** (checked by review; the only
committed values are non-sensitive local defaults).

| Variable | Required by | Purpose |
|---|---|---|
| `JWT_SECRET` | **all 4 services** (startup fails fast without it) | HS256 signing secret, ≥ 32 bytes (Base64-decoded if valid, else raw UTF-8). Same value everywhere. |
| `ADMIN_USERNAME` / `ADMIN_PASSWORD` | account-service | Seeds the demo admin on first start (e.g. `admin` / `Admin123!`). |
| `ACCOUNT_MONGODB_URI` | account-service (optional) | Overrides `mongodb://localhost:27017/ridelink_account_db` |
| `RIDE_MANAGEMENT_MONGODB_URI` | ride-management-service (optional) | Overrides `mongodb://localhost:27017/ridelink_ride_db` |
| `RIDELINK_MONGODB_URI` | fare-payment-service (optional) | Overrides `mongodb://localhost:27017/ridelink_fare_payment_db` |
| `RIDE_VEHICLE_MONGODB_URI` | driver-vehicle-service (optional) | Overrides `mongodb://localhost:27017/driver_db` |

> Note: Spring Boot 4 renamed the connection property to `spring.mongodb.uri`
> (the older `spring.data.mongodb.uri` is silently ignored).

## Run Locally

Start MongoDB first, then — in four terminals (PowerShell) — from the
repository root:

```powershell
$env:JWT_SECRET = "<base64 secret, same in every terminal>"
$env:ADMIN_USERNAME = "admin"; $env:ADMIN_PASSWORD = "Admin123!"   # account only

mvn -f fare-payment-service\pom.xml        spring-boot:run   # 8080
mvn -f account-service\pom.xml             spring-boot:run   # 8081
mvn -f ride-management-service\pom.xml     spring-boot:run   # 8082
mvn -f driver-vehicle-service\pom.xml      spring-boot:run   # 8083
```

Each service opens its Swagger UI in the browser on startup.

### Sample credentials

| Role | Identifier | Password |
|---|---|---|
| ADMIN (seeded) | `admin` | `Admin123!` |

Passengers/drivers are created at runtime (`POST /api/accounts/register`) — the
Postman **Account** folder does this and stores the tokens automatically.

## Run Tests

```powershell
mvn -f account-service\pom.xml         test   #   9 tests
mvn -f ride-management-service\pom.xml test   #  58 tests
mvn -f fare-payment-service\pom.xml    test   #  33 tests
mvn -f driver-vehicle-service\pom.xml  test   #   6 tests
```

**Total: 106 tests, all green.** Tests need no environment variables (each
supplies a random `JWT_SECRET` at runtime) and no running MongoDB.

## Continuous Integration

[`.github/workflows/ci.yml`](.github/workflows/ci.yml) runs on every push to
`develop`/`main`, every pull request, and on manual dispatch:

- matrix build over all four services (`mvn -B -ntp -f <service>/pom.xml test`)
- Java 21 (Temurin) + Maven dependency cache
- `mongo:8` service container with a health check (integration-safe; unit tests
  themselves don't require it)
- `fail-fast: false` — all four jobs report independently

Run history: [Actions](https://github.com/anojanselvarathinam/RideLink-Backend/actions).

## API Documentation (Swagger / OpenAPI)

| Service | Swagger UI | OpenAPI JSON |
|---|---|---|
| Account | http://localhost:8081/swagger-ui.html | http://localhost:8081/v3/api-docs |
| Ride Management | http://localhost:8082/swagger-ui.html | http://localhost:8082/v3/api-docs |
| Fare & Payment | http://localhost:8080/swagger-ui.html | http://localhost:8080/v3/api-docs |
| Driver & Vehicle | http://localhost:8083/swagger-ui.html | http://localhost:8083/v3/api-docs |

Exported specifications are committed under [`docs/api/`](docs/api)
(`account-openapi.json`, `ride-openapi.json`, `fare-openapi.json`,
`driver-openapi.json`). Regenerate with the services running:

```powershell
Invoke-RestMethod http://localhost:8081/v3/api-docs | ConvertTo-Json -Depth 100 > docs\api\account-openapi.json   # etc.
```

Per-service endpoint tables and access rules: each service's `README.md`.

## Postman Collection

[`postman/RideLink.postman_collection.json`](postman/RideLink.postman_collection.json)
(+ [`RideLink.local.postman_environment.json`](postman/RideLink.local.postman_environment.json)).

Four folders — **Account → Ride Management → Fare & Payment → Driver &
Vehicle** — with 41 requests covering the happy paths and the negative
scenarios required by the brief (401 unauthenticated, 400 validation, 403 RBAC,
CARD over-limit decline, no receipt for a failed payment, invalid state
transitions, not-found):

```powershell
npx -y newman run postman\RideLink.postman_collection.json -e postman\RideLink.local.postman_environment.json
```

Latest CLI run: **54 requests, 96 assertions, 0 failures**
([`docs/evidence/00-postman-newman.txt`](docs/evidence/00-postman-newman.txt)).

## Evidence

Everything under [`docs/evidence/`](docs/evidence):

| File | Content |
|---|---|
| `00-summary.md` | 20-step end-to-end run — 20/20 PASS (register/login → ride lifecycle → estimate → finalize → payment → receipt, incl. negatives) |
| `00-postman-newman.txt` | Newman run of the full collection (96/96 assertions) |
| `00-unit-tests.txt` | 106 unit tests across the four services |
| `04-inter-service.log` | Service logs proving the Fare → Ride Management call with JWT propagation |
| `01-…20-*.md` | One file per end-to-end step (request/response bodies) |
| `README-runs.md` | Startup commands, ports, credentials used in the runs |

## Diagrams

- System workflow: [`docs/ridelink-microservices-workflow.png`](docs/ridelink-microservices-workflow.png)
  (source: `.mmd`, `.svg`, `.md`)
- Figures for the technical report: [`docs/figures/`](docs/figures)

## Repository Structure

```text
RideLink-Backend/
├── .github/workflows/ci.yml       # CI (4-service matrix)
├── account-service/               # identity + JWT issuer        (8081)
├── ride-management-service/       # ride lifecycle               (8082)
├── fare-payment-service/          # fares, payments, receipts    (8080)
├── driver-vehicle-service/        # drivers, vehicles, location  (8083)
├── postman/                       # collection + local environment
├── scripts/evidence-run.ps1       # scripted 20-step e2e capture
└── docs/
    ├── api/                       # exported OpenAPI specs
    ├── evidence/                  # test + e2e + CI evidence
    └── figures/                   # report diagrams
```

## Team Members and Service Ownership

| Team Member | Assigned Microservice | Branch Name |
|---|---|---|
| S. Anojan | Account Service | `account-service` |
| G. Sujany | Driver & Vehicle Service | `driver-vehicle-service` |
| R. Rakulan | Ride Management Service | `feature/ride-management-service` |
| S. Hithurshan | Fare & Payment Service | `fare-payment-service` |

Each service's `README.md` documents its endpoints, configuration, tests, and
known limitations; ownership is per-member, integration happens on `develop`.

# Account Service

Part of the RideLink microservices system. Owned by: S. Anojan.

## Overview

Account Service is the identity provider for RideLink. It registers and
authenticates passengers and drivers, manages account profiles and status, and
**issues the JWTs consumed by all three other services** (it is the only
service that knows user passwords).

## Technology Stack

- Java 21
- Spring Boot 4.1.1
- Maven (wrapper included)
- MongoDB
- Spring Security (JWT issuer, HS256)
- Springdoc OpenAPI (Swagger UI)
- JUnit 5 + Mockito

## Responsibilities

- Passenger/Driver self-registration (admins are seeded, never registered)
- Login → signed JWT (Bearer, 1-hour expiry)
- Own-profile reads/updates, password change, self-deactivation
- Admin operations: list/get/block-unblock passenger & driver accounts

## Configuration

Default service port:

```text
8081
```

Default MongoDB database:

```text
ridelink_account_db
```

MongoDB connection property:

```properties
spring.mongodb.uri=${ACCOUNT_MONGODB_URI:mongodb://localhost:27017/ridelink_account_db}
```

Set `ACCOUNT_MONGODB_URI` to override the local MongoDB URI.

### Environment variables

| Variable | Required | Purpose |
|---|---|---|
| `JWT_SECRET` | **Yes** — startup fails fast without it | HS256 signing secret shared with the other three services. Base64-decoded if possible, otherwise raw UTF-8; ≥ 32 bytes. Never committed to the repository. |
| `ADMIN_USERNAME` | **Yes** on first start | Username of the seeded demo admin (e.g. `admin`). |
| `ADMIN_PASSWORD` | **Yes** on first start | Password of the seeded demo admin (e.g. `Admin123!`). |

On first startup the service seeds one `ADMIN` account from
`ADMIN_USERNAME`/`ADMIN_PASSWORD` (skipped if an admin already exists). All
three values are environment-only — nothing sensitive is committed.

```powershell
$env:JWT_SECRET = "<your base64 secret>"
$env:ADMIN_USERNAME = "admin"
$env:ADMIN_PASSWORD = "Admin123!"
```

## Prerequisites

- Java 21
- MongoDB Community Edition

## Run Locally

From this directory on Windows:

```powershell
$env:JWT_SECRET = "<your base64 secret>"
$env:ADMIN_USERNAME = "admin"
$env:ADMIN_PASSWORD = "Admin123!"
.\mvnw.cmd spring-boot:run
```

## Run Tests

```powershell
.\mvnw.cmd test
```

The suite has **9 tests** covering registration rules, login/token issuing,
profile and password flows, admin-only access control, validation, and
Mongo-independent Spring context loading. Tests provide their own random
`JWT_SECRET`, so no environment setup is needed to run them.

## Authentication Model

- **Registration** accepts only `PASSENGER` or `DRIVER`
  (`role: ADMIN` → `400 Only PASSENGER or DRIVER registration is allowed`).
- **Login** uses an `identifier`: an email address for passengers/drivers, or
  the configured username for the admin. Only `ACTIVE` accounts can log in.
- **JWT**: HS256, signed with `JWT_SECRET`, issued by this service
  (issuer claim), 1-hour expiry, returned as `{ "token": "...", "accountId": "..." }`
  and sent as `Authorization: Bearer <token>`. The other three services validate
  the same secret independently (shared secret, no cross-service call at
  request time).
- **Account status**: `ACTIVE` / deactivated / admin-blocked. Deactivated or
  blocked accounts cannot log in; admins can block/unblock via
  `PATCH /api/accounts/admin/users/{accountId}/status`.

### Sample credentials

| Role | Identifier | Password |
|---|---|---|
| ADMIN (seeded) | `admin` | `Admin123!` |
| PASSENGER / DRIVER | registered at runtime | chosen at registration |

## API Documentation

Swagger UI: [http://localhost:8081/swagger-ui.html](http://localhost:8081/swagger-ui.html)

OpenAPI JSON: [http://localhost:8081/v3/api-docs](http://localhost:8081/v3/api-docs)

Exported specification (committed): [`../docs/api/account-openapi.json`](../docs/api/account-openapi.json)

## Postman

Collection: [`../postman/RideLink.postman_collection.json`](../postman/RideLink.postman_collection.json)
→ folder **Account** (run this folder **first**: it creates fresh accounts with
timestamped emails and stores `passengerToken`/`driverToken`/`adminToken` in the
environment for the other three folders).

CLI verification (all four services running):

```powershell
npx -y newman run postman\RideLink.postman_collection.json -e postman\RideLink.local.postman_environment.json
```

## Endpoints

| Method | Endpoint | Access | Description |
|---|---|---|---|
| POST | `/api/accounts/register` | Public | Register a PASSENGER or DRIVER |
| POST | `/api/accounts/login` | Public | Log in, returns JWT |
| GET | `/api/accounts/me` | Any authenticated | Own profile |
| PUT | `/api/accounts/me` | Any authenticated | Update own profile |
| PUT | `/api/accounts/me/password` | Any authenticated | Change own password |
| PATCH | `/api/accounts/me/deactivate` | Any authenticated | Deactivate own account |
| GET | `/api/accounts/admin/users` | ADMIN | List passenger & driver accounts |
| GET | `/api/accounts/admin/users/{accountId}` | ADMIN | Get one account |
| PATCH | `/api/accounts/admin/users/{accountId}/status` | ADMIN | Block / unblock an account |

## Validation and Errors

Error bodies use `{ "error": "<message>" }`:

| Status | When |
|---|---|
| 400 | Validation failure (missing fields, invalid email, short password, disallowed role) |
| 401 | Wrong credentials / inactive account at login |
| 403 | Insufficient role (e.g. passenger calling an `/admin` endpoint) |
| 404 | Account not found |

## Known Limitations

- Single access token, 1-hour expiry; no refresh-token flow.
- Password reset by email/SMS is not implemented (admins unblock; users change
  their own password while logged in).

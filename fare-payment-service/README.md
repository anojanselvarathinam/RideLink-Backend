# Fare & Payment Service

Part of the RideLink microservices system. Owned by: S. Hithurshan (member 4).

## Overview

Fare & Payment Service calculates ride fares, finalizes them against the ride's
actual distance (looked up from Ride Management Service), records simulated
payments, and issues receipts. It never reads another service's database — all
cross-service data comes from REST calls.

## Technology Stack

- Java 21
- Spring Boot 4.1.1
- Maven (wrapper included)
- MongoDB
- Spring Security (JWT resource server, HS256)
- Springdoc OpenAPI (Swagger UI)
- JUnit 5 + Mockito

## Responsibilities

- Fare estimation: `LKR 300 + LKR 120 × distanceKm`
- Fare finalization against the completed ride's actual distance
- Simulated payment recording (CASH / CARD) with over-limit decline
- Receipt issuance for completed payments
- Compatibility endpoint consumed by Ride Management Service (fare lookup by ride)

## Configuration

Default service port:

```text
8080
```

Default MongoDB database:

```text
ridelink_fare_payment_db
```

MongoDB connection property:

```properties
spring.mongodb.uri=${RIDELINK_MONGODB_URI:mongodb://localhost:27017/ridelink_fare_payment_db}
```

Set `RIDELINK_MONGODB_URI` to override the local MongoDB URI.

Ride Management Service base URL (used during finalize):

```properties
ride-management.base-url=http://localhost:8082
```

### Environment variables

| Variable | Required | Purpose |
|---|---|---|
| `JWT_SECRET` | **Yes** — startup fails fast without it | HS256 signing secret shared with the other three services. Base64-decoded if possible, otherwise used as raw UTF-8. Must be ≥ 32 bytes. Never committed to the repository. |

```powershell
$env:JWT_SECRET = "<your base64 secret>"
```

## Prerequisites

- Java 21
- MongoDB Community Edition
- Ride Management Service running (optional — finalize falls back to the
  estimated distance if it is unreachable, see below)

## Run Locally

From this directory on Windows:

```powershell
$env:JWT_SECRET = "<your base64 secret>"
.\mvnw.cmd spring-boot:run
```

The Swagger UI opens in the default browser on startup
(`ridelink.swagger.auto-open=true`).

## Run Tests

```powershell
.\mvnw.cmd test
```

The suite has **33 tests** covering the fare calculator (rounding, worked
examples), fare lifecycle, payment rules (amount matching, CARD over-limit
decline, failed payments issuing no receipt), controller APIs, validation,
RBAC/authorization rules, and Mongo-independent Spring context loading.
Tests provide their own random `JWT_SECRET` via `@DynamicPropertySource`, so no
environment setup is needed to run them.

## API Documentation

Swagger UI: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)

OpenAPI JSON: [http://localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs)

Exported specification (committed): [`../docs/api/fare-openapi.json`](../docs/api/fare-openapi.json)

## Postman

Collection: [`../postman/RideLink.postman_collection.json`](../postman/RideLink.postman_collection.json)
→ folder **Fare & Payment** (happy path + 5 negative scenarios).

The folder is self-contained: its pre-request script builds a completed
8.5 km ride through Ride Management before estimating, so it can be run on its
own after the **Account** folder has supplied tokens.

CLI verification (requires all four services running):

```powershell
npx -y newman run postman\RideLink.postman_collection.json -e postman\RideLink.local.postman_environment.json
```

Latest run: **54 requests, 96 assertions, 0 failures**
([`../docs/evidence/00-postman-newman.txt`](../docs/evidence/00-postman-newman.txt)).

## Fare Calculation

```
amount = 300 + 120 × distanceKm        (LKR, rounded to 2 decimals, HALF_UP)
```

| distanceKm | amount |
|---|---|
| 5.0 (estimate) | LKR 900.00 |
| 8.5 (actual, completed ride) | LKR 1,320.00 |

### Fare lifecycle

```text
ESTIMATED  --finalize-->  CONFIRMED
```

- **`POST /fares/estimate`** — stores a fare using the distance supplied in the
  request (`distanceSource = REQUEST`).
- **`POST /fares/{id}/finalize`** (DRIVER/ADMIN) — fetches the completed ride's
  actual distance from Ride Management Service
  (`GET /rides/{rideId}`) and recalculates the amount
  (`distanceSource = RIDE_MANAGEMENT`).

### Inter-service communication (1 of the 2 required interactions)

Finalize makes a synchronous REST call to Ride Management Service and
**propagates the caller's `Authorization: Bearer <JWT>` header**, so the call is
authenticated end-to-end (verified in
[`../docs/evidence/04-inter-service.log`](../docs/evidence/04-inter-service.log)).

Fail-open fallback: if Ride Management Service is unreachable or the ride cannot
be read, finalization falls back to the fare's estimated distance
(`distanceSource = ESTIMATE`) and logs a warning — the service stays available
instead of failing the payment flow. No cross-service database access.

## Payment Rules

Payment request: `{ "fareId", "amount", "method": "CASH" | "CARD" }`

- `amount` must equal the **confirmed** fare amount exactly, otherwise
  `400 Bad Request` (problem body, see below).
- **CASH** → `COMPLETED`.
- **CARD above LKR 50,000** → `FAILED` (declined; recorded as a failed attempt).
  At or below the limit → `COMPLETED`.
- A receipt exists **only** for `COMPLETED` payments. Requesting the receipt of
  a `FAILED` payment returns `404 Not Found`.
- Payment id and receipt id are returned in the response body and stored in the
  Postman environment for the next request in the chain.

## Access Control

| Endpoint | Anonymous | PASSENGER | DRIVER | ADMIN |
|---|---|---|---|---|
| `POST /fares/estimate` | 401 | ✔ | ✔ | ✔ |
| `POST /fares/{id}/finalize` | 401 | **403** | ✔ | ✔ |
| `POST /payments` | 401 | ✔ | — | ✔ |
| Reads (GET fares/payments/receipts) | 401 | ✔ | ✔ | ✔ |

## Endpoints

| Method | Endpoint | Description |
|---|---|---|
| POST | `/fares/estimate` | Estimate a fare |
| POST | `/fares/{id}/finalize` | Finalize a fare (actual distance) |
| GET | `/fares` | List fares |
| GET | `/fares/{id}` | Get a fare by id |
| GET | `/fares/ride/{rideId}` | Get all fares of a ride |
| POST | `/payments` | Record a simulated payment |
| GET | `/payments` | List payments |
| GET | `/payments/{id}` | Get a payment by id |
| GET | `/payments/fare/{fareId}` | Get all payments of a fare |
| GET | `/receipts` | List receipts |
| GET | `/receipts/{id}` | Get a receipt by id |
| GET | `/receipts/payment/{paymentId}` | Get the receipt of a payment |

## Validation and Errors

- Validation / rule violations → `400` with a problem-style body:

```json
{ "timestamp": "...", "status": 400, "error": "Bad Request", "message": "...", "path": "/payments" }
```

- Missing/invalid token → `401`; insufficient role → `403`; unknown
  fare/payment/receipt → `404` (including "receipt of a failed payment").

## Evidence

- Newman/Postman run: [`../docs/evidence/00-postman-newman.txt`](../docs/evidence/00-postman-newman.txt)
- End-to-end scenario (20 steps, incl. estimate → finalize → payment → receipt): [`../docs/evidence/00-summary.md`](../docs/evidence/00-summary.md)
- Inter-service log proof: [`../docs/evidence/04-inter-service.log`](../docs/evidence/04-inter-service.log)

## Known Limitations

- Payment processing is simulated (no real payment gateway); CARD declines are
  enforced by the amount rule only.
- If Ride Management Service is down at finalize time, the fare is confirmed
  with the estimated distance (fail-open), which may differ slightly from the
  true distance-driven amount.

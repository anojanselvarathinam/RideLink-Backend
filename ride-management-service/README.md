# Ride Management Service

## Overview

Ride Management Service handles RideLink ride requests, pickup and destination details, driver assignment, ride lifecycle updates, cancellation, retrieval, and a compatibility endpoint for Fare & Payment Service.

## Technology Stack

- Java 21
- Spring Boot 4.1.1
- Maven
- MongoDB

## Configuration

Default service port:

```text
8082
```

Default MongoDB database:

```text
ridelink_ride_db
```

MongoDB connection property:

```properties
spring.mongodb.uri=${RIDE_MANAGEMENT_MONGODB_URI:mongodb://localhost:27017/ridelink_ride_db}
```

Set `RIDE_MANAGEMENT_MONGODB_URI` to override the local MongoDB URI.

### Environment variables

| Variable | Required | Purpose |
|---|---|---|
| `JWT_SECRET` | **Yes** — startup fails fast without it | HS256 secret shared with the other three services (validate-only here; Account Service issues the tokens). ≥ 32 bytes; never committed. |
| `RIDE_MANAGEMENT_MONGODB_URI` | No | Overrides the local MongoDB URI (below). |

## Prerequisites

- Java 21
- MongoDB Community Edition

## Run Locally

From this directory on Windows:

```powershell
$env:JWT_SECRET = "<your base64 secret>"
.\mvnw.cmd spring-boot:run
```

## Run Tests

From this directory on Windows:

```powershell
.\mvnw.cmd test
```

The current test suite has 58 tests covering domain lifecycle rules, service logic, controller APIs, validation, negative scenarios, the Driver & Vehicle eligibility interaction, Fare & Payment compatibility, and Mongo-independent Spring context loading.

## API Documentation

Swagger UI:

[http://localhost:8082/swagger-ui/index.html](http://localhost:8082/swagger-ui/index.html)

OpenAPI JSON:

[http://localhost:8082/v3/api-docs](http://localhost:8082/v3/api-docs)

## Postman

Postman collection and local environment:

- `../postman/RideLink.postman_collection.json`
- `../postman/RideLink.local.postman_environment.json`

The collection includes a Ride Management happy path, negative scenarios, and Fare & Payment compatibility checks.

## Ride Lifecycle

Standard lifecycle:

```text
REQUESTED
-> ASSIGNED
-> ACCEPTED
-> IN_PROGRESS
-> COMPLETED
```

Cancellation is allowed from:

- `REQUESTED`
- `ASSIGNED`
- `ACCEPTED`

Cancellation is rejected after a ride reaches `IN_PROGRESS`, `COMPLETED`, or `CANCELLED`.

## Endpoint Summary

| Method | Endpoint | Purpose |
| --- | --- | --- |
| `POST` | `/api/rides` | Create a ride request |
| `GET` | `/api/rides` | List rides, optionally filtered by passenger, driver, or status |
| `GET` | `/api/rides/{rideId}` | Retrieve one ride |
| `PATCH` | `/api/rides/{rideId}/assign-driver` | Assign an ONLINE driver to a requested ride (verified via Driver &amp; Vehicle Service) |
| `PATCH` | `/api/rides/{rideId}/accept` | Move an assigned ride to accepted |
| `PATCH` | `/api/rides/{rideId}/start` | Move an accepted ride to in progress |
| `PATCH` | `/api/rides/{rideId}/complete` | Complete an in-progress ride and store actual distance |
| `PATCH` | `/api/rides/{rideId}/cancel` | Cancel a ride when cancellation is allowed |
| `GET` | `/rides/{rideId}` | Fare & Payment compatibility endpoint |

`GET /rides/{rideId}` is a compatibility endpoint for Fare & Payment Service. It returns:

- `rideId`
- `status`
- `distanceKm`

For completed rides, `distanceKm` maps from the stored `actualDistance`.

## Validation and Errors

The service returns structured error responses for common API failures:

- `400` validation or malformed request errors
- `404` ride not found, or target driver not found in Driver & Vehicle Service
- `409` invalid lifecycle transition, or target driver is OFFLINE (`DRIVER_NOT_AVAILABLE`)

Validation covers required passenger ID, pickup and destination details, driver ID, cancellation reason, valid coordinates, and positive actual distance.

## Security Status

Ride Management Service is a JWT resource server. Every endpoint requires
`Authorization: Bearer <JWT>` (401 otherwise), except Swagger/OpenAPI paths.
Tokens are issued by Account Service and validated locally against the shared
`JWT_SECRET` (HS256).

| Endpoints | Required role |
|---|---|
| `POST /api/rides` | PASSENGER or ADMIN |
| `PATCH .../assign-driver`, `/accept`, `/start`, `/complete` | DRIVER or ADMIN |
| `PATCH .../cancel` | PASSENGER, DRIVER, or ADMIN |
| `GET /api/rides...`, `GET /rides/{rideId}` | Any authenticated user |

## Integration Dependencies

### Outbound: Ride → Driver & Vehicle Service (workflow 4)

On `PATCH /api/rides/{rideId}/assign-driver` the service verifies the
candidate driver **before** the assignment is stored:

```http
GET http://localhost:8083/api/drivers/{driverId}   (DRIVER_SERVICE_BASE_URL)
```

| Verdict | Behaviour |
|---|---|
| driver exists and `ONLINE` | assignment proceeds |
| driver exists but `OFFLINE` | `409 DRIVER_NOT_AVAILABLE` — a clear error, not a fake assignment |
| driver unknown (`404` from driver service) | `404 DRIVER_NOT_FOUND` |
| driver service unreachable | **fails open** — assignment proceeds, fallback logged |

The caller's `Authorization: Bearer` token is propagated on the outbound call
(see `client/DriverVehicleClient.java`).

## Fare & Payment Integration

Fare & Payment Service can call:

```http
GET /rides/{rideId}
```

This returns the ride projection needed for fare finalization. The response maps Ride Management `actualDistance` to `distanceKm`.

## Known Limitations

- The `assign-driver` eligibility check verifies driver existence and ONLINE status only; service-area matching and busy/en-route state are not yet applied (the Driver & Vehicle Service currently exposes ONLINE/OFFLINE as its availability signal).
- Authentication and role-based authorization are implemented (JWT, see Security Status); there is no refresh-token flow yet.
- Fare calculation and payment processing are owned by Fare & Payment Service; Ride Management only exposes ride distance/status data for compatibility.

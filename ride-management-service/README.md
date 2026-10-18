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

Spring Boot 4 uses `spring.mongodb.uri`. The old `spring.data.mongodb.uri` is not the supported connection property for this version.

## Prerequisites

- Java 21
- MongoDB Community Edition

## Run Locally

From this directory on Windows:

```powershell
.\scripts\Start-VivaDemo.ps1
```

The local demo launcher generates a fresh random signing key in process memory, creates three demo identities, and binds the service to `127.0.0.1:8082`. MongoDB must already be running. It does not create sample rides or change existing records. It uses offline Maven and does not install dependencies. This is a local demonstration identity setup, not an Account Service login implementation.

The generated private Postman environment is `target/viva/RideLink.viva.postman_environment.json` (Git-ignored). Tokens expire after 8 hours; restart the demo and reimport the environment for the next day's viva. Never commit or share this file. For normal integrated startup, supply a Base64 `RIDELINK_JWT_SECRET` decoding to at least 32 bytes and use `./mvnw.cmd spring-boot:run`.

See [VIVA_DEMO.md](VIVA_DEMO.md) for the Tanglish demo sequence and clipboard commands.

## Run Tests

From this directory on Windows:

```powershell
.\mvnw.cmd -o test
```

The test suite covers domain lifecycle rules, service logic, controller APIs, validation, negative scenarios, JWT roles and passenger ownership, Fare & Payment compatibility, and Mongo-independent Spring context loading. See the current Maven summary for the exact test count. Repository mocks and the test profile mean these tests do not verify real MongoDB persistence.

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

For the local demo, import the generated private environment instead of the blank tracked environment. The tracked environment contains empty `passengerToken`, `adminToken`, and `driverToken` placeholders. Both normal requests and pre-request setup calls use the appropriate role token. `passengerId` must match the passenger JWT's `accountId`.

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
| `PATCH` | `/api/rides/{rideId}/assign-driver` | Assign a driver ID to a requested ride |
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
- `401` missing or invalid JWT
- `403` incorrect role, passenger ownership violation, or missing account identity for a passenger action
- `404` ride not found
- `409` invalid lifecycle transition

Validation covers required passenger ID, pickup and destination details, driver ID, cancellation reason, valid coordinates, and positive actual distance.

## Security Status

Ride APIs require an HS256 bearer JWT. `RIDELINK_JWT_SECRET` must be Base64 and decode to at least 32 bytes. The JWT `role` claim is converted to a Spring role; `accountId` identifies the passenger for create/cancel ownership checks.

| Operation | Permission |
| --- | --- |
| Create | PASSENGER, body passengerId must equal JWT accountId |
| Read/list, including Fare compatibility | Authenticated JWT |
| Assign driver | ADMIN |
| Accept/start/complete | DRIVER |
| Cancel | PASSENGER owning the ride, or ADMIN |
| Swagger/OpenAPI | Public |

Assigned-driver ownership and read ownership scoping are not implemented. The local demo tokens do not prove Account Service integration. No login endpoint is added to Ride Management.

## Integration Dependencies

Driver & Vehicle integration is pending because no usable Driver & Vehicle API contract currently exists.

The current `assign-driver` endpoint accepts an externally supplied `driverId`. Future integration should validate:

- driver existence
- availability
- eligibility or service area
- busy or available state

No Driver & Vehicle API paths are assumed by this service yet.

## Fare & Payment Integration

Fare & Payment Service can call:

```http
GET /rides/{rideId}
```

This returns the ride projection needed for fare finalization. The response maps Ride Management `actualDistance` to `distanceKm`.

## Known Limitations

- Driver availability and eligibility are not validated until the Driver & Vehicle Service contract is available.
- Assigned-driver ownership is pending a trusted Account-to-Driver identity mapping; a DRIVER role alone currently permits lifecycle actions on another driver's ride.
- Read/list endpoints require authentication but do not restrict results to the caller's rides.
- Real Account token issuance, Driver Service calls, and Fare Service calls remain integration work.
- Fare calculation and payment processing are owned by Fare & Payment Service; Ride Management only exposes ride distance/status data for compatibility.

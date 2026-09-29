# Driver & Vehicle Service

Part of the RideLink microservices system. Owned by: Sujany George Stanislas.

## Responsibilities
- Driver operational profile and vehicle details
- Availability status management (ONLINE / OFFLINE / ON_RIDE)
- Simulated current location
- Retrieval of eligible available drivers for ride assignment

## Tech Stack
- Java 21, Spring Boot 4.1.1
- Spring Data MongoDB (database: `driver_db`, owned only by this service)
- Spring Security with stateless JWT (HS256) authentication and role-based authorisation
- Springdoc OpenAPI (Swagger UI)
- JUnit 5 + Mockito

## Prerequisites
- Java 21
- Maven (wrapper included)
- MongoDB running on `localhost:27017`

## Configuration
Set these environment variables (nothing secret is committed):

| Variable | Required | Description |
|----------|----------|-------------|
| `JWT_SECRET` | yes | Shared HS256 secret, at least 32 characters. Must be the same value the Account Service signs tokens with. |
| `MONGODB_URI` | no | Defaults to `mongodb://localhost:27017/driver_db` |

PowerShell example:
```powershell
$env:JWT_SECRET = "replace-with-a-long-shared-secret-32chars+"
.\mvnw.cmd spring-boot:run
```
The service runs on port **8082**.

## Authentication and roles
Send `Authorization: Bearer <jwt>`. The token must be signed with `JWT_SECRET` (HS256) and contain:
- `sub` – the user id
- `role` – `PASSENGER`, `DRIVER` or `ADMIN` (a `roles` list is also accepted)

Missing/invalid/expired token -> `401`. Valid token without the required role -> `403`.

## API documentation
Swagger UI: http://localhost:8082/swagger-ui.html (use **Authorize** and paste the JWT)

## Endpoints
| Method | Endpoint | Roles | Description |
|--------|----------|-------|-------------|
| POST | `/api/drivers` | DRIVER, ADMIN | Create a driver profile |
| GET | `/api/drivers` | ADMIN | List all drivers |
| GET | `/api/drivers/{id}` | any authenticated | Get driver by id |
| PATCH | `/api/drivers/{id}/availability?status=` | DRIVER, ADMIN | Set ONLINE / OFFLINE / ON_RIDE |
| PATCH | `/api/drivers/{id}/location` | DRIVER, ADMIN | Update simulated location |
| GET | `/api/drivers/available?serviceArea=&pickupLat=&pickupLng=` | any authenticated | Eligible drivers (used by Ride Management) |
| DELETE | `/api/drivers/{id}` | ADMIN | Delete a driver |

## Business rules
- One driver profile per `userId`; vehicle numbers are unique (case-insensitive) -> `409` on duplicates.
- A new driver starts `OFFLINE`.
- A driver must have a current location before going `ONLINE` -> `409` otherwise.
- **Eligible driver** = `ONLINE` and in the requested service area (case-insensitive). If `pickupLat` and `pickupLng` are both supplied, results are sorted nearest first (haversine distance); supplying only one is a `400`.
- A driver who is `ON_RIDE` cannot be deleted -> `409`.

## Error format
```json
{ "timestamp": "...", "status": 400, "error": "Bad Request", "message": "Validation failed",
  "fieldErrors": { "vehicleNumber": "Vehicle number is required" } }
```

## Running tests
```
.\mvnw.cmd test
```
Unit tests need no database. `DriverVehicleServiceApplicationTests` only loads the Spring context (it does not connect to MongoDB).

## Sample data
```json
{ "userId": 1, "vehicleNumber": "WP-CAB-1234", "vehicleType": "CAR", "serviceArea": "Jaffna" }
```
Location: `{ "currentLat": 9.6615, "currentLng": 80.0255 }`

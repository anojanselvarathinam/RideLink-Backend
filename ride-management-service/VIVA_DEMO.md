# Ride Management viva demo

## 1. Naalai demo start pannurathu

MongoDB already running irukkanum. Ride Management folder terminal-la:

```powershell
.\scripts\Start-VivaDemo.ps1
```

Execution policy script-ai block pannina, indha one process-ku mattum:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Start-VivaDemo.ps1
```

Terminal open-a irukkanum. Service stop panna andha terminal-la Ctrl+C. Port already occupied-na script existing service-ai stop pannaathu.

Agent background-la start pannina demo-ai naalai restart panna, indha commands order-la run pannunga:

```powershell
.\scripts\Stop-VivaDemo.ps1
.\scripts\Start-VivaDemo.ps1
```

Stop helper port 8082-la indha workspace Ride Java process thaan irukka nu verify pannithaan stop pannum. MongoDB/other services-ai stop pannaathu.

Swagger: http://localhost:8082/swagger-ui/index.html

OpenAPI: http://localhost:8082/v3/api-docs

Demo tokens 8 hours valid. Naalai launcher-ai fresh-a run panni, Postman environment-ai marubadi import pannunga. Restart aana pazhaya tokens work aagaathu.

## 2. Swagger Authorize

Vera PowerShell terminal-la Ride Management folder-kku vaanga. Thevaiyaana role token-ai clipboard-kku copy pannunga:

```powershell
.\scripts\Copy-VivaToken.ps1 -Role PASSENGER
.\scripts\Copy-VivaToken.ps1 -Role ADMIN
.\scripts\Copy-VivaToken.ps1 -Role DRIVER
```

Moonu commands-ai ore nerathula run panna vendaam; ippo thevaiyaana role command mattum run pannunga. Swagger Authorize box-la paste pannunga. Token mattum paste pannunga; `Bearer ` prefix add panna vendaam. Role maathumbothu Logout panni puthiya token paste pannunga. Tokens/chat/screenshots share panna vendaam.

## 3. Happy path

1. PASSENGER authorize. `POST /api/rides` > Try it out > indha JSON > Execute:

```json
{
  "passengerId": "P001",
  "pickup": {"placeName": "Colombo Fort", "latitude": 6.9344, "longitude": 79.8428},
  "destination": {"placeName": "Bambalapitiya", "latitude": 6.8936, "longitude": 79.8563}
}
```

Expected 201, status REQUESTED. Response `id` copy pannunga; adhu thaan rideId.

2. `GET /api/rides/{rideId}` > copied ID > Execute. Expected 200.
3. ADMIN authorize. `PATCH /api/rides/{rideId}/assign-driver`, body `{"driverId":"D001"}`. Expected 200 ASSIGNED.
4. DRIVER authorize. `PATCH /api/rides/{rideId}/accept`, body illai. Expected 200 ACCEPTED.
5. Same DRIVER. `PATCH /api/rides/{rideId}/start`, body illai. Expected 200 IN_PROGRESS.
6. Same DRIVER. `PATCH /api/rides/{rideId}/complete`, body `{"actualDistance":8.5}`. Expected 200 COMPLETED.
7. `GET /rides/{rideId}`. Expected rideId, COMPLETED, distanceKm 8.5.
8. PASSENGER authorize. Separate new ride create pannunga. Adhoda ID use panni `PATCH /api/rides/{rideId}/cancel`, body `{"reason":"Plans changed"}`. Expected 200 CANCELLED.

Completed ride-ai cancellation happy path-ku use panna vendaam.

## 4. Negative checks

- Logout > GET rides: 401.
- PASSENGER > assign-driver: 403.
- PASSENGER > create, pickup placeName blank: 400.
- PASSENGER > passengerId P999 use panni create: 403.
- Fresh REQUESTED ride > DRIVER start: 409.
- Valid token > GET missing ride ID: 404.
- Valid completed ride > PASSENGER cancel: 409.

## 5. MongoDB Compass

Default local URI `mongodb://localhost:27017`. Database `ridelink_ride_db`, collection `rides`. First successful POST-kku appuram collection create aagum. Response id-oda same document-ai kaattunga. PATCH-ku appuram refresh panni status, actualDistance, timestamps kaattunga. MongoDB ObjectId-aana response ID-ku Compass filter example: `{ "_id": ObjectId("COPIED_24_HEX_ID") }`.

Custom `RIDE_MANAGEMENT_MONGODB_URI` irunthaa andha configured database-ai use pannunga. Existing `test.rides` data-ai launcher migrate/delete pannaathu.

## 6. Postman

Import `../postman/RideLink.postman_collection.json` and `target/viva/RideLink.viva.postman_environment.json`. Generated environment-ai select pannunga. Happy Path folder-ai order-la run pannunga. Cancellation/negative cases fresh rides create pannum; demo requests database-la records write pannum. Git-la tracked environment-la real tokens save panna vendaam.

## 7. Lecturer kettaa endha file?

Main Java folder: `src/main/java/com/ridelink/ride_management_service/`.

| Kelvi | File |
| --- | --- |
| APIs | controller/RideController.java |
| Business logic | service/RideService.java |
| Allowed status changes | service/RideLifecycleValidator.java |
| Validation | dto/CreateRideRequest.java, dto/LocationRequest.java |
| JWT and roles | config/SecurityConfig.java |
| Passenger identity | security/AuthenticatedRideUser.java |
| Mongo save/find | repository/RideRepository.java |
| Mongo document | entity/Ride.java |
| Automatic timestamps | config/MongoAuditingConfig.java |
| Swagger bearer setup | config/OpenApiConfig.java |
| Fare projection | controller/FareRideCompatibilityController.java |

## 8. Honest limitations

Driver availability/existence API integration, assigned-driver ownership, read ownership scoping, real Account login/token issuance and real Fare integration pending. Local generated JWT demo thaan; complete integrated authentication system nu solla vendaam. Automated tests mock MongoDB; Compass demo separate persistence evidence.

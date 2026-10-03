# Step 15 - NEGATIVE 2 - invalid distance (-5 km) validation

- **When**: 2026-09-29 18:18:03
- **Request**: `POST http://localhost:8080/fares/estimate`
- **Expected**: HTTP 400

## Request body
```json
{
    "destinationLocation":  "B",
    "distanceKm":  -5,
    "rideId":  "RIDE-EV-20260929181803",
    "pickupLocation":  "A"
}
```

## Response: HTTP 400
```json
{"timestamp":"2026-09-29T12:48:07.088688900Z","status":400,"error":"Bad Request","message":"Validation failed - distanceKm: distanceKm must be greater than 0","path":"/fares/estimate"}
```

**Result**: PASS 

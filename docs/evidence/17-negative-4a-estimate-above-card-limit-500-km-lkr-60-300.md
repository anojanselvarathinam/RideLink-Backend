# Step 17 - NEGATIVE 4a - estimate above CARD limit (500 km -> LKR 60,300)

- **When**: 2026-09-29 18:18:03
- **Request**: `POST http://localhost:8080/fares/estimate`
- **Expected**: HTTP 201, amount 60300

## Request body
```json
{
    "destinationLocation":  "Colombo",
    "distanceKm":  500,
    "rideId":  "RIDE-EV-BIG-20260929181803",
    "pickupLocation":  "Jaffna"
}
```

## Response: HTTP 201
```json
{"rideId":"RIDE-EV-BIG-20260929181803","amount":60300.00,"status":"ESTIMATED","destinationLocation":"Colombo","distanceKm":500.0,"distanceSource":"REQUEST","id":"6abbb3877ec1cfa4e42be7fa","pickupLocation":"Jaffna"}
```

**Result**: PASS 

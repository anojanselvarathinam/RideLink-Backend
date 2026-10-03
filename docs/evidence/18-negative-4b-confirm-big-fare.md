# Step 18 - NEGATIVE 4b - confirm big fare

- **When**: 2026-09-29 18:18:03
- **Request**: `POST http://localhost:8080/fares/6abbb3877ec1cfa4e42be7fa/finalize`
- **Expected**: HTTP 200 + amount 60300

## Request body
```json

```

## Response: HTTP 200
```json
{"rideId":"RIDE-EV-BIG-20260929181803","amount":60300.00,"status":"CONFIRMED","destinationLocation":"Colombo","distanceKm":500.0,"distanceSource":"ESTIMATE","id":"6abbb3877ec1cfa4e42be7fa","pickupLocation":"Jaffna"}
```

**Result**: PASS 

# Step 11 - Finalize fare (actual 8.5 km -> LKR 1320.00, distance fetched from ride-service)

- **When**: 2026-09-29 18:18:03
- **Request**: `POST http://localhost:8080/fares/6abbb3857ec1cfa4e42be7f7/finalize`
- **Expected**: HTTP 2xx, amount 1320.00

## Request body
```json

```

## Response: HTTP 200
```json
{"rideId":"6abbb38446c36fda261fe7a5","amount":1320.00,"status":"CONFIRMED","destinationLocation":"Bambalapitiya","distanceKm":8.5,"distanceSource":"RIDE_MANAGEMENT","id":"6abbb3857ec1cfa4e42be7f7","pickupLocation":"Colombo Fort"}
```

**Result**: PASS 

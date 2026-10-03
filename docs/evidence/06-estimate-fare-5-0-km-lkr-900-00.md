# Step 06 - Estimate fare (5.0 km -> LKR 900.00)

- **When**: 2026-09-29 18:18:03
- **Request**: `POST http://localhost:8080/fares/estimate`
- **Expected**: HTTP 200, amount 900.00

## Request body
```json
{
    "destinationLocation":  "Bambalapitiya",
    "distanceKm":  5,
    "rideId":  "6abbb38446c36fda261fe7a5",
    "pickupLocation":  "Colombo Fort"
}
```

## Response: HTTP 201
```json
{"rideId":"6abbb38446c36fda261fe7a5","amount":900.00,"status":"ESTIMATED","destinationLocation":"Bambalapitiya","distanceKm":5.0,"distanceSource":"REQUEST","id":"6abbb3857ec1cfa4e42be7f7","pickupLocation":"Colombo Fort"}
```

**Result**: PASS 

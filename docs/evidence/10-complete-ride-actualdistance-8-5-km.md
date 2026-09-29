# Step 10 - Complete ride (actualDistance 8.5 km)

- **When**: 2026-09-29 18:18:03
- **Request**: `PATCH http://localhost:8082/api/rides/6abbb38446c36fda261fe7a5/complete`
- **Expected**: HTTP 2xx + COMPLETED

## Request body
```json
{
    "actualDistance":  8.5
}
```

## Response: HTTP 200
```json
{"id":"6abbb38446c36fda261fe7a5","passengerId":"6abbb38310376b29ddc6ed1c","driverId":"6abbb38410376b29ddc6ed1d","pickup":{"placeName":"Colombo Fort","latitude":6.9344,"longitude":79.8428},"destination":{"placeName":"Bambalapitiya","latitude":6.8936,"longitude":79.8563},"status":"COMPLETED","estimatedFare":null,"finalFare":null,"actualDistance":8.5,"cancellationReason":null,"requestedAt":"2026-09-29T12:48:04.738Z","assignedAt":"2026-09-29T12:48:05.839Z","acceptedAt":"2026-09-29T12:48:05.922Z","startedAt":"2026-09-29T12:48:06.009Z","completedAt":"2026-09-29T12:48:06.103676200Z","cancelledAt":null,"createdAt":"2026-09-29T12:48:04.739Z","updatedAt":"2026-09-29T12:48:06.103676200Z"}
```

**Result**: PASS 

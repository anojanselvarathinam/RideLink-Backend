# Step 07 - Assign driver

- **When**: 2026-09-29 18:18:03
- **Request**: `PATCH http://localhost:8082/api/rides/6abbb38446c36fda261fe7a5/assign-driver`
- **Expected**: HTTP 2xx

## Request body
```json
{
    "driverId":  "6abbb38410376b29ddc6ed1d"
}
```

## Response: HTTP 200
```json
{"id":"6abbb38446c36fda261fe7a5","passengerId":"6abbb38310376b29ddc6ed1c","driverId":"6abbb38410376b29ddc6ed1d","pickup":{"placeName":"Colombo Fort","latitude":6.9344,"longitude":79.8428},"destination":{"placeName":"Bambalapitiya","latitude":6.8936,"longitude":79.8563},"status":"ASSIGNED","estimatedFare":null,"finalFare":null,"actualDistance":null,"cancellationReason":null,"requestedAt":"2026-09-29T12:48:04.738Z","assignedAt":"2026-09-29T12:48:05.839391200Z","acceptedAt":null,"startedAt":null,"completedAt":null,"cancelledAt":null,"createdAt":"2026-09-29T12:48:04.739Z","updatedAt":"2026-09-29T12:48:05.839391200Z"}
```

**Result**: PASS 

# Step 05 - Create ride

- **When**: 2026-09-29 18:18:03
- **Request**: `POST http://localhost:8082/api/rides`
- **Expected**: HTTP 201 + ride id

## Request body
```json
{
    "pickup":  {
                   "placeName":  "Colombo Fort",
                   "longitude":  79.8428,
                   "latitude":  6.9344
               },
    "passengerId":  "6abbb38310376b29ddc6ed1c",
    "destination":  {
                        "placeName":  "Bambalapitiya",
                        "longitude":  79.8563,
                        "latitude":  6.8936
                    }
}
```

## Response: HTTP 201
```json
{"id":"6abbb38446c36fda261fe7a5","passengerId":"6abbb38310376b29ddc6ed1c","driverId":null,"pickup":{"placeName":"Colombo Fort","latitude":6.9344,"longitude":79.8428},"destination":{"placeName":"Bambalapitiya","latitude":6.8936,"longitude":79.8563},"status":"REQUESTED","estimatedFare":null,"finalFare":null,"actualDistance":null,"cancellationReason":null,"requestedAt":"2026-09-29T12:48:04.738211200Z","assignedAt":null,"acceptedAt":null,"startedAt":null,"completedAt":null,"cancelledAt":null,"createdAt":"2026-09-29T12:48:04.739210400Z","updatedAt":"2026-09-29T12:48:04.739210400Z"}
```

**Result**: PASS 

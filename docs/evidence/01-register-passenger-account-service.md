# Step 01 - Register PASSENGER (account-service)

- **When**: 2026-09-29 18:18:03
- **Request**: `POST http://localhost:8081/api/accounts/register`
- **Expected**: HTTP 2xx

## Request body
```json
{
    "email":  "ev.passenger.20260929181803@ridelink.test",
    "fullName":  "Evidence Passenger",
    "password":  "***",
    "phoneNumber":  "0770000001",
    "role":  "PASSENGER"
}
```

## Response: HTTP 201
```json
{"email":"ev.passenger.20260929181803@ridelink.test","fullName":"Evidence Passenger","id":"6abbb38310376b29ddc6ed1c","phoneNumber":"0770000001","role":"PASSENGER","status":"ACTIVE"}
```

**Result**: PASS 

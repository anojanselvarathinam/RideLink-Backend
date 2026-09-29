# Step 03 - Register DRIVER (for finalize RBAC)

- **When**: 2026-09-29 18:18:03
- **Request**: `POST http://localhost:8081/api/accounts/register`
- **Expected**: HTTP 2xx

## Request body
```json
{
    "email":  "ev.driver.20260929181803@ridelink.test",
    "fullName":  "Evidence Driver",
    "password":  "***",
    "phoneNumber":  "0770000002",
    "role":  "DRIVER"
}
```

## Response: HTTP 201
```json
{"email":"ev.driver.20260929181803@ridelink.test","fullName":"Evidence Driver","id":"6abbb38410376b29ddc6ed1d","phoneNumber":"0770000002","role":"DRIVER","status":"ACTIVE"}
```

**Result**: PASS 

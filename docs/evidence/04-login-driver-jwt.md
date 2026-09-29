# Step 04 - Login DRIVER -> JWT

- **When**: 2026-09-29 18:18:03
- **Request**: `POST http://localhost:8081/api/accounts/login`
- **Expected**: HTTP 200 + token

## Request body
```json
{
    "identifier":  "ev.driver.20260929181803@ridelink.test",
    "password":  "***"
}
```

## Response: HTTP 200
```json
{"token":"eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJldi5kcml2ZXIuMjAyNjA5MjkxODE4MDNAcmlkZWxpbmsudGVzdCIsImFjY291bnRJZCI6IjZhYmJiMzg0MTAzNzZiMjlkZGM2ZWQxZCIsInJvbGUiOiJEUklWRVIiLCJpYXQiOjE3OTA2ODYwODQsImV4cCI6MTc5MDY4OTY4NH0.CFarczMIokL-9agxEC44Pu4jNnoPJHXI1L3AzCdc1wA","accountId":"6abbb38410376b29ddc6ed1d","email":"ev.driver.20260929181803@ridelink.test","fullName":"Evidence Driver","role":"DRIVER","status":"ACTIVE","tokenType":"Bearer"}
```

**Result**: PASS 

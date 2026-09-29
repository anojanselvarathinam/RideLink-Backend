# Step 02 - Login PASSENGER -> JWT

- **When**: 2026-09-29 18:18:03
- **Request**: `POST http://localhost:8081/api/accounts/login`
- **Expected**: HTTP 200 + token

## Request body
```json
{
    "identifier":  "ev.passenger.20260929181803@ridelink.test",
    "password":  "***"
}
```

## Response: HTTP 200
```json
{"token":"eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJldi5wYXNzZW5nZXIuMjAyNjA5MjkxODE4MDNAcmlkZWxpbmsudGVzdCIsImFjY291bnRJZCI6IjZhYmJiMzgzMTAzNzZiMjlkZGM2ZWQxYyIsInJvbGUiOiJQQVNTRU5HRVIiLCJpYXQiOjE3OTA2ODYwODQsImV4cCI6MTc5MDY4OTY4NH0.eiFrSYH3WqJ5CzZmRYM8dEmd9hIHmmsdloGMeAgjHDs","accountId":"6abbb38310376b29ddc6ed1c","email":"ev.passenger.20260929181803@ridelink.test","fullName":"Evidence Passenger","role":"PASSENGER","status":"ACTIVE","tokenType":"Bearer"}
```

**Result**: PASS 

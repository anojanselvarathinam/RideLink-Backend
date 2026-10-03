# Step 12 - Pay with CASH

- **When**: 2026-09-29 18:18:03
- **Request**: `POST http://localhost:8080/payments`
- **Expected**: HTTP 2xx + COMPLETED

## Request body
```json
{
    "amount":  1320.00,
    "method":  "CASH",
    "fareId":  "6abbb3857ec1cfa4e42be7f7"
}
```

## Response: HTTP 201
```json
{"fareId":"6abbb3857ec1cfa4e42be7f7","amount":1320.00,"method":"CASH","status":"COMPLETED","id":"6abbb3867ec1cfa4e42be7f8"}
```

**Result**: PASS 

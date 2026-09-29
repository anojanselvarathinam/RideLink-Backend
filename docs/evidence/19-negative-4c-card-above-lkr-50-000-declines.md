# Step 19 - NEGATIVE 4c - CARD above LKR 50,000 declines

- **When**: 2026-09-29 18:18:03
- **Request**: `POST http://localhost:8080/payments`
- **Expected**: FAILED status

## Request body
```json
{
    "amount":  60300.00,
    "method":  "CARD",
    "fareId":  "6abbb3877ec1cfa4e42be7fa"
}
```

## Response: HTTP 201
```json
{"fareId":"6abbb3877ec1cfa4e42be7fa","amount":60300.00,"method":"CARD","status":"FAILED","id":"6abbb3877ec1cfa4e42be7fb"}
```

**Result**: PASS 

# Step 20 - NEGATIVE 5 - no receipt exists for FAILED payment

- **When**: 2026-09-29 18:18:03
- **Request**: `GET http://localhost:8080/receipts/payment/6abbb3877ec1cfa4e42be7fb`
- **Expected**: HTTP 404

## Request body
```json

```

## Response: HTTP 404
```json
{"timestamp":"2026-09-29T12:48:07.477288100Z","status":404,"error":"Not Found","message":"No receipt for payment: 6abbb3877ec1cfa4e42be7fb","path":"/receipts/payment/6abbb3877ec1cfa4e42be7fb"}
```

**Result**: PASS 

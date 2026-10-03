# Step 13 - Retrieve receipt for completed payment

- **When**: 2026-09-29 18:18:03
- **Request**: `GET http://localhost:8080/receipts/payment/6abbb3867ec1cfa4e42be7f8`
- **Expected**: HTTP 200 + receipt

## Request body
```json

```

## Response: HTTP 200
```json
{"paymentId":"6abbb3867ec1cfa4e42be7f8","issuedAt":"2026-09-29T12:48:06.743Z","details":"Ride 6abbb38446c36fda261fe7a5 | Colombo Fort -> Bambalapitiya | CASH payment of LKR 1320.00","id":"6abbb3867ec1cfa4e42be7f9"}
```

**Result**: PASS 

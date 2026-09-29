# RideLink integrated workflow - evidence summary

- **Run at**: 2026-09-29 18:18:03
- **System**: fare :8080, account :8081, ride :8082 (MongoDB :27017)
- **Result**: **ALL 20 STEPS PASSED**

| # | Step | Expected | Actual | Result | File |
|---|------|----------|--------|--------|------|
| 01 | Register PASSENGER (account-service) | HTTP 2xx | HTTP 201 | PASS | 01-register-passenger-account-service.md |
| 02 | Login PASSENGER -> JWT | HTTP 200 + token | HTTP 200 | PASS | 02-login-passenger-jwt.md |
| 03 | Register DRIVER (for finalize RBAC) | HTTP 2xx | HTTP 201 | PASS | 03-register-driver-for-finalize-rbac.md |
| 04 | Login DRIVER -> JWT | HTTP 200 + token | HTTP 200 | PASS | 04-login-driver-jwt.md |
| 05 | Create ride | HTTP 201 + ride id | HTTP 201 | PASS | 05-create-ride.md |
| 06 | Estimate fare (5.0 km -> LKR 900.00) | HTTP 200, amount 900.00 | HTTP 201 | PASS | 06-estimate-fare-5-0-km-lkr-900-00.md |
| 07 | Assign driver | HTTP 2xx | HTTP 200 | PASS | 07-assign-driver.md |
| 08 | Driver accepts ride | HTTP 2xx | HTTP 200 | PASS | 08-driver-accepts-ride.md |
| 09 | Start ride | HTTP 2xx | HTTP 200 | PASS | 09-start-ride.md |
| 10 | Complete ride (actualDistance 8.5 km) | HTTP 2xx + COMPLETED | HTTP 200 | PASS | 10-complete-ride-actualdistance-8-5-km.md |
| 11 | Finalize fare (actual 8.5 km -> LKR 1320.00, distance fetched from ride-service) | HTTP 2xx, amount 1320.00 | HTTP 200 | PASS | 11-finalize-fare-actual-8-5-km-lkr-1320-00-distance-fetched-from-ride-service.md |
| 12 | Pay with CASH | HTTP 2xx + COMPLETED | HTTP 201 | PASS | 12-pay-with-cash.md |
| 13 | Retrieve receipt for completed payment | HTTP 200 + receipt | HTTP 200 | PASS | 13-retrieve-receipt-for-completed-payment.md |
| 14 | NEGATIVE 1 - estimate without token | HTTP 401 | HTTP 401 | PASS | 14-negative-1-estimate-without-token.md |
| 15 | NEGATIVE 2 - invalid distance (-5 km) validation | HTTP 400 | HTTP 400 | PASS | 15-negative-2-invalid-distance-5-km-validation.md |
| 16 | NEGATIVE 3 - PASSENGER tries finalize (RBAC) | HTTP 403 | HTTP 403 | PASS | 16-negative-3-passenger-tries-finalize-rbac.md |
| 17 | NEGATIVE 4a - estimate above CARD limit (500 km -> LKR 60,300) | HTTP 201, amount 60300 | HTTP 201 | PASS | 17-negative-4a-estimate-above-card-limit-500-km-lkr-60-300.md |
| 18 | NEGATIVE 4b - confirm big fare | HTTP 200 + amount 60300 | HTTP 200 | PASS | 18-negative-4b-confirm-big-fare.md |
| 19 | NEGATIVE 4c - CARD above LKR 50,000 declines | FAILED status | HTTP 201 | PASS | 19-negative-4c-card-above-lkr-50-000-declines.md |
| 20 | NEGATIVE 5 - no receipt exists for FAILED payment | HTTP 404 | HTTP 404 | PASS | 20-negative-5-no-receipt-exists-for-failed-payment.md |

## What this proves
- End-to-end workflow: register -> login -> estimate -> ride lifecycle -> finalize -> payment -> receipt
- Inter-service call #1: fare-payment fetched the ACTUAL distance (8.5 km) from
  ride-management during finalize (see 04-inter-service.log)
- Inter-service interaction #2: account-service issued the JWT that all services accepted
- Negative cases: 401 unauthenticated, 400 validation, 403 RBAC,
  CARD > LKR 50,000 declined with NO receipt (404)
- Fare rule evidence: 300 + 120 x km  (5.0 -> 900.00, 8.5 -> 1320.00)

# Running the system for evidence capture

All four services need the **same** `JWT_SECRET` (they validate each other's
tokens). MongoDB must already be running (`C:\MongoDB\bin\mongod.exe`).

## 1. Set the secret (once per terminal session you use)

Generate a Base64 signing key yourself and use the **same value in every
terminal below** (all four services must share it). No key is stored in this
repository — secrets are environment-only (no secrets in Git).

```powershell
$env:JWT_SECRET = [Convert]::ToBase64String((1..32 | ForEach-Object { Get-Random -Max 256 }))
```

## 2. Start each service in its own terminal

Logs are tee'd into `docs\evidence\logs\` so the script can extract
inter-service proof afterwards.

```powershell
# Terminal 1 - fare-payment (8080)
$env:JWT_SECRET = "<value generated in step 1 - identical for all four services>"
mvn -f "C:\Users\hithu\OneDrive\Desktop\AD-ridelink\RideLink-Backend\fare-payment-service\pom.xml" spring-boot:run 2>&1 |
  Tee-Object -FilePath "C:\Users\hithu\OneDrive\Desktop\AD-ridelink\RideLink-Backend\docs\evidence\logs\fare.log"

# Terminal 2 - account-service (8081)
# ADMIN_USERNAME/ADMIN_PASSWORD seed the default admin account on first start
# (used for the demo login; they are env-only, never committed).
$env:JWT_SECRET = "<value generated in step 1 - identical for all four services>"
$env:ADMIN_USERNAME = "admin"
$env:ADMIN_PASSWORD = "Admin123!"
mvn -f "C:\Users\hithu\OneDrive\Desktop\AD-ridelink\RideLink-Backend\account-service\pom.xml" spring-boot:run 2>&1 |
  Tee-Object -FilePath "C:\Users\hithu\OneDrive\Desktop\AD-ridelink\RideLink-Backend\docs\evidence\logs\account.log"

# Terminal 3 - ride-management (8082)
$env:JWT_SECRET = "<value generated in step 1 - identical for all four services>"
mvn -f "C:\Users\hithu\OneDrive\Desktop\AD-ridelink\RideLink-Backend\ride-management-service\pom.xml" spring-boot:run 2>&1 |
  Tee-Object -FilePath "C:\Users\hithu\OneDrive\Desktop\AD-ridelink\RideLink-Backend\docs\evidence\logs\ride.log"

# Terminal 4 - driver-vehicle (8083) - optional for the script, needed for the demo
$env:JWT_SECRET = "<value generated in step 1 - identical for all four services>"
mvn -f "C:\Users\hithu\OneDrive\Desktop\AD-ridelink\RideLink-Backend\driver-vehicle-service\pom.xml" spring-boot:run 2>&1 |
  Tee-Object -FilePath "C:\Users\hithu\OneDrive\Desktop\AD-ridelink\RideLink-Backend\docs\evidence\logs\driver.log"
```

Wait until each prints `Started ... in X seconds` (fare also auto-opens Swagger).

## 3. Run the evidence capture

```powershell
powershell -ExecutionPolicy Bypass -File "C:\Users\hithu\OneDrive\Desktop\AD-ridelink\RideLink-Backend\scripts\evidence-run.ps1"
```

Output lands in `docs\evidence\`:
- `00-summary.md` — PASS/FAIL table (report-ready)
- `01..NN-*.md` — every request/response pair
- `04-inter-service.log` — proof fare-payment called ride-management

Exit code = number of failed steps (0 = perfect).

Seeded demo credentials (account-service, created on first successful start):
`admin` / `Admin123!` (login identifier = `admin`, email `admin@ridelink.com`).

## 4. Stop the services

`Ctrl+C` in each terminal.

<#
	RideLink - joint end-to-end evidence capture script (IT3130 group assignment).

	Runs the full integrated workflow against a LIVE local system and writes
	report-ready request/response evidence files to docs\evidence\.

	PREREQUISITES
	  1. MongoDB running            (localhost:27017)
	  2. fare-payment       :8080
	  3. account-service    :8081
	  4. ride-management    :8082
	  5. all services started with the SAME env var:  $env:JWT_SECRET
	     (driver-vehicle :8083 is optional for this script)

	USAGE
	   powershell -ExecutionPolicy Bypass -File scripts\evidence-run.ps1

	EXIT CODE = number of failed steps (0 = all green).
#>
param(
	[string]$FareBase    = "http://localhost:8080",
	[string]$AccountBase = "http://localhost:8081",
	[string]$RideBase    = "http://localhost:8082"
)

$ErrorActionPreference = "Stop"
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

$RepoRoot = Split-Path $PSScriptRoot -Parent
$Ev       = Join-Path $RepoRoot "docs\evidence"
$Logs     = Join-Path $Ev "logs"
New-Item -ItemType Directory -Force $Logs | Out-Null

$RunStamp = Get-Date -Format "yyyy-MM-dd HH:mm:ss"
$Results  = New-Object System.Collections.ArrayList
$StepNo   = 0

# ---------------------------------------------------------------- helpers ----

function Write-Head($text) { Write-Host "`n$text" -ForegroundColor Cyan }

function Invoke-Api {
	param([string]$Method, [string]$Url, [string]$Body, [string]$Token)
	$h = @{}
	if ($Body)  { $h["Content-Type"] = "application/json" }
	if ($Token) { $h["Authorization"] = "Bearer $Token" }
	$ireq = @{ Uri = $Url; Method = $Method; Headers = $h; UseBasicParsing = $true; TimeoutSec = 30 }
	# Never pass -Body on a body-less request: GET + -Body "" throws
	# "Cannot send a content-body with this verb-type" before hitting the server.
	if ($Body) { $ireq.Body = $Body }
	try {
		$r = Invoke-WebRequest @ireq
		return @{ status = [int]$r.StatusCode; body = [string]$r.Content }
	} catch {
		$resp = $_.Exception.Response
		if ($resp) {
			$sr  = New-Object System.IO.StreamReader($resp.GetResponseStream())
			$txt = $sr.ReadToEnd(); $sr.Close()
			return @{ status = [int]$resp.StatusCode; body = $txt }
		}
		return @{ status = 0; body = $_.Exception.Message }
	}
}

function Get-Field {
	param([string]$json, [string[]]$names)
	try { $o = $json | ConvertFrom-Json } catch { return $null }
	foreach ($n in $names) {
		$p = $o.PSObject.Properties[$n]
		if ($p -and $p.Value) { return [string]$p.Value }
	}
	return $null
}

# Saves one evidence file and records the PASS/FAIL verdict.
function Add-Step {
	param([string]$Title, [string]$Method, [string]$Url,
		  [string]$ReqBody, [hashtable]$Res, [string]$Expected, [bool]$Pass, [string]$Note = "")
	$script:StepNo++
	$id = "{0:00}" -f $Script:StepNo
	$file = "$id-" + (($Title.ToLower() -replace '[^a-z0-9]+', '-').Trim('-')) + ".md"
	$md = @"
# Step $id - $Title

- **When**: $RunStamp
- **Request**: ``$Method $Url``
- **Expected**: $Expected

## Request body
``````json
$ReqBody
``````

## Response: HTTP $($Res.status)
``````json
$($Res.body)
``````

**Result**: $(if ($Pass) { 'PASS' } else { 'FAIL' }) $Note
"@
	Set-Content -Path (Join-Path $Ev $file) -Value $md -Encoding UTF8
	$null = $Script:Results.Add([pscustomobject]@{
		Id = $id; Title = $Title; Expected = $Expected
		Actual = "HTTP $($Res.status)"; Pass = $Pass; File = $file
	})
	$color = if ($Pass) { "Green" } else { "Red" }
	Write-Host ("  [{0}] {1} {2} - {3}" -f $(if ($Pass) { "PASS" } else { "FAIL" }), $id, $Title, "HTTP $($Res.status)") -ForegroundColor $color
}

# ------------------------------------------------------------- preflight ----
Write-Head "0. Preflight - checking services are up"
$missing = @()
foreach ($p in @(@{n="fare 8080";u=$FareBase}, @{n="account 8081";u=$AccountBase}, @{n="ride 8082";u=$RideBase})) {
	try { Invoke-WebRequest -Uri ($p.u + "/swagger-ui.html") -UseBasicParsing -TimeoutSec 5 -ErrorAction Stop | Out-Null } catch {
		if (-not $_.Exception.Response) { $missing += $p.n }
	}
}
if ($missing.Count -gt 0) {
	Write-Host ("NOT RUNNING: " + ($missing -join ", ")) -ForegroundColor Red
	Write-Host "Start the services (see docs\evidence\README-runs.md) and re-run." -ForegroundColor Yellow
	exit 99
}
Write-Host "  fare / account / ride reachable" -ForegroundColor Green

# Clear step files from any previous run (keep README-runs.md).
Get-ChildItem $Ev -Filter "*.md" | Where-Object { $_.Name -match '^\d\d-' } | Remove-Item -Force
Remove-Item (Join-Path $Ev "04-inter-service.log") -ErrorAction SilentlyContinue

# ------------------------------------------------- 1. register + login ------
Write-Head "1. Authentication (account-service)"
$runId   = Get-Date -Format "yyyyMMddHHmmss"
$pwd     = "Evidence!123"
$passMail = "ev.passenger.$runId@ridelink.test"
$drvMail  = "ev.driver.$runId@ridelink.test"

$r = Invoke-Api POST "$AccountBase/api/accounts/register" (@{
	fullName = "Evidence Passenger"; email = $passMail; password = $pwd
	phoneNumber = "0770000001"; role = "PASSENGER"
} | ConvertTo-Json)
Add-Step "Register PASSENGER (account-service)" POST "$AccountBase/api/accounts/register" (@{
	fullName = "Evidence Passenger"; email = $passMail; password = "***"
	phoneNumber = "0770000001"; role = "PASSENGER"
} | ConvertTo-Json) $r "HTTP 2xx" ($r.status -ge 200 -and $r.status -lt 300)

$r = Invoke-Api POST "$AccountBase/api/accounts/login" (@{
	identifier = $passMail; password = $pwd
} | ConvertTo-Json)
$passToken = Get-Field $r.body @("token")
Add-Step "Login PASSENGER -> JWT" POST "$AccountBase/api/accounts/login" (@{
	identifier = $passMail; password = "***"
} | ConvertTo-Json) $r "HTTP 200 + token" ($r.status -eq 200 -and $passToken)
$passId = Get-Field $r.body @("accountId", "id")

$r = Invoke-Api POST "$AccountBase/api/accounts/register" (@{
	fullName = "Evidence Driver"; email = $drvMail; password = $pwd
	phoneNumber = "0770000002"; role = "DRIVER"
} | ConvertTo-Json)
Add-Step "Register DRIVER (for finalize RBAC)" POST "$AccountBase/api/accounts/register" (@{
	fullName = "Evidence Driver"; email = $drvMail; password = "***"
	phoneNumber = "0770000002"; role = "DRIVER"
} | ConvertTo-Json) $r "HTTP 2xx" ($r.status -ge 200 -and $r.status -lt 300)

$r = Invoke-Api POST "$AccountBase/api/accounts/login" (@{
	identifier = $drvMail; password = $pwd
} | ConvertTo-Json)
$drvToken = Get-Field $r.body @("token")
Add-Step "Login DRIVER -> JWT" POST "$AccountBase/api/accounts/login" (@{
	identifier = $drvMail; password = "***"
} | ConvertTo-Json) $r "HTTP 200 + token" ($r.status -eq 200 -and $drvToken)
$drvId = Get-Field $r.body @("accountId", "id")

if (-not $passToken -or -not $drvToken) {
	Write-Host "FATAL: no JWT obtained - aborting (check JWT_SECRET + account-service)." -ForegroundColor Red
	exit 98
}

# --------------------------------------------------- 2. ride creation -------
Write-Head "2. Ride creation (ride-management-service)"
$rideBody = @{
	passengerId = $passId
	pickup      = @{ placeName = "Colombo Fort";    latitude = 6.9344; longitude = 79.8428 }
	destination = @{ placeName = "Bambalapitiya"; latitude = 6.8936; longitude = 79.8563 }
} | ConvertTo-Json -Depth 5
$r = Invoke-Api POST "$RideBase/api/rides" $rideBody $passToken
$rideId = [regex]::Match($r.body, '"rideId"\s*:\s*"([^"]+)"').Groups[1].Value
if (-not $rideId) { $rideId = [regex]::Match($r.body, '"id"\s*:\s*"([^"]+)"').Groups[1].Value }
Add-Step "Create ride" POST "$RideBase/api/rides" $rideBody $r "HTTP 201 + ride id" ($r.status -ge 200 -and $r.status -lt 300 -and $rideId)

# -------------------------------------------------- 3. fare estimate --------
Write-Head "3. Fare estimate (documented rule: 300 + 120 x distanceKm)"
$estBody = @{
	rideId = $rideId; pickupLocation = "Colombo Fort"
	destinationLocation = "Bambalapitiya"; distanceKm = 5.0
} | ConvertTo-Json
$r = Invoke-Api POST "$FareBase/fares/estimate" $estBody $passToken
$fareId = Get-Field $r.body @("fareId", "id")
if (-not $fareId) { $fareId = [regex]::Match($r.body, '"(?:fareId|id)"\s*:\s*"([^"]+)"').Groups[1].Value }
Add-Step "Estimate fare (5.0 km -> LKR 900.00)" POST "$FareBase/fares/estimate" $estBody $r `
	"HTTP 200, amount 900.00" (($r.status -eq 200 -or $r.status -eq 201) -and $r.body -match '900')

# --------------------------------------------- 4. ride lifecycle ------------
Write-Head "4. Ride lifecycle (assign -> accept -> start -> complete)"

# Ride RBAC: assign/accept/start/complete -> DRIVER or ADMIN, create -> PASSENGER
$r = Invoke-Api PATCH "$RideBase/api/rides/$rideId/assign-driver" (@{ driverId = $drvId } | ConvertTo-Json) $drvToken
Add-Step "Assign driver" PATCH "$RideBase/api/rides/$rideId/assign-driver" (@{ driverId = $drvId } | ConvertTo-Json) $r "HTTP 2xx" ($r.status -ge 200 -and $r.status -lt 300)

$r = Invoke-Api PATCH "$RideBase/api/rides/$rideId/accept" $null $drvToken
Add-Step "Driver accepts ride" PATCH "$RideBase/api/rides/$rideId/accept" "" $r "HTTP 2xx" ($r.status -ge 200 -and $r.status -lt 300)

$r = Invoke-Api PATCH "$RideBase/api/rides/$rideId/start" $null $drvToken
Add-Step "Start ride" PATCH "$RideBase/api/rides/$rideId/start" "" $r "HTTP 2xx" ($r.status -ge 200 -and $r.status -lt 300)

$completeBody = @{ actualDistance = 8.5 } | ConvertTo-Json
$r = Invoke-Api PATCH "$RideBase/api/rides/$rideId/complete" $completeBody $drvToken
Add-Step "Complete ride (actualDistance 8.5 km)" PATCH "$RideBase/api/rides/$rideId/complete" $completeBody $r "HTTP 2xx + COMPLETED" (($r.status -ge 200 -and $r.status -lt 300) -and $r.body -match 'COMPLETED')

# --------------------------------- 4. finalize (INTER-SERVICE CALL) ---------
Write-Head "4. Finalize fare - fare-payment CALLS ride-management for actual distance"
$r = Invoke-Api POST "$FareBase/fares/$fareId/finalize" $null $drvToken
$finalOk = ($r.status -ge 200 -and $r.status -lt 300) -and $r.body -match '1320'
Add-Step "Finalize fare (actual 8.5 km -> LKR 1320.00, distance fetched from ride-service)" `
	POST "$FareBase/fares/$fareId/finalize" "" $r "HTTP 2xx, amount 1320.00" $finalOk

$payAmount = "1320.00"
$m = [regex]::Match($r.body, '"(?:finalAmount|totalAmount|amount|finalFare)"\s*:\s*"?([0-9]+(?:\.[0-9]{1,2})?)')
if ($m.Success) { $payAmount = $m.Groups[1].Value }

# ------------------------------------------------- 5. payment + receipt -----
Write-Head "5. Simulated payment + receipt"
$payBody = @{ fareId = $fareId; amount = [decimal]$payAmount; method = "CASH" } | ConvertTo-Json
$r = Invoke-Api POST "$FareBase/payments" $payBody $passToken
$paymentId = [regex]::Match($r.body, '"paymentId"\s*:\s*"([^"]+)"').Groups[1].Value
if (-not $paymentId) { $paymentId = [regex]::Match($r.body, '"id"\s*:\s*"([^"]+)"').Groups[1].Value }
Add-Step "Pay with CASH" POST "$FareBase/payments" $payBody $r "HTTP 2xx + COMPLETED" (($r.status -ge 200 -and $r.status -lt 300) -and $r.body -match 'COMPLETED')

$r = Invoke-Api GET "$FareBase/receipts/payment/$paymentId" $null $passToken
Add-Step "Retrieve receipt for completed payment" GET "$FareBase/receipts/payment/$paymentId" "" $r "HTTP 200 + receipt" ($r.status -eq 200 -and $r.body -match '"paymentId"|issuedAt|details')

# ---------------------------------------------------- 6. negative cases -----
Write-Head "6. Negative cases (brief: at least two failures)"

$r = Invoke-Api GET "$FareBase/fares/estimate" $null $null
Add-Step "NEGATIVE 1 - estimate without token" GET "$FareBase/fares/estimate" "" $r "HTTP 401" ($r.status -eq 401)

$badEst = @{ rideId = "RIDE-EV-$runId"; pickupLocation = "A"; destinationLocation = "B"; distanceKm = -5 } | ConvertTo-Json
$r = Invoke-Api POST "$FareBase/fares/estimate" $badEst $passToken
Add-Step "NEGATIVE 2 - invalid distance (-5 km) validation" POST "$FareBase/fares/estimate" $badEst $r "HTTP 400" ($r.status -eq 400)

$r = Invoke-Api POST "$FareBase/fares/$fareId/finalize" $null $passToken
Add-Step "NEGATIVE 3 - PASSENGER tries finalize (RBAC)" POST "$FareBase/fares/$fareId/finalize" "" $r "HTTP 403" ($r.status -eq 403)

# A fare ABOVE the CARD decline limit (LKR 50,000): 300 + 120 x 500 km = 60,300.
# Uses a synthetic ride id on purpose - finalize falls back to the ESTIMATE
# distance (fail-open), so the confirmed amount stays 60,300.00.
$bigEst = @{
	rideId = "RIDE-EV-BIG-$runId"; pickupLocation = "Jaffna"
	destinationLocation = "Colombo"; distanceKm = 500
} | ConvertTo-Json
$r = Invoke-Api POST "$FareBase/fares/estimate" $bigEst $passToken
$bigFareId = [regex]::Match($r.body, '"(?:fareId|id)"\s*:\s*"([^"]+)"').Groups[1].Value
Add-Step "NEGATIVE 4a - estimate above CARD limit (500 km -> LKR 60,300)" POST "$FareBase/fares/estimate" $bigEst $r `
	"HTTP 201, amount 60300" (($r.status -eq 201 -or $r.status -eq 200) -and $r.body -match '60300')

$r = Invoke-Api POST "$FareBase/fares/$bigFareId/finalize" $null $drvToken
$bigAmount = "60300.00"
$m2 = [regex]::Match($r.body, '"amount"\s*:\s*"?([0-9]+(?:\.[0-9]{1,2})?)')
if ($m2.Success) { $bigAmount = $m2.Groups[1].Value }
Add-Step "NEGATIVE 4b - confirm big fare" POST "$FareBase/fares/$bigFareId/finalize" "" $r `
	"HTTP 200 + amount 60300" (($r.status -ge 200 -and $r.status -lt 300) -and $r.body -match '60300')

$cardBody = @{ fareId = $bigFareId; amount = [decimal]$bigAmount; method = "CARD" } | ConvertTo-Json
$r = Invoke-Api POST "$FareBase/payments" $cardBody $passToken
$failedPaymentId = [regex]::Match($r.body, '"paymentId"\s*:\s*"([^"]+)"').Groups[1].Value
if (-not $failedPaymentId) { $failedPaymentId = [regex]::Match($r.body, '"id"\s*:\s*"([^"]+)"').Groups[1].Value }
Add-Step "NEGATIVE 4c - CARD above LKR 50,000 declines" POST "$FareBase/payments" $cardBody $r "FAILED status" ($r.body -match 'FAILED')

$r = Invoke-Api GET "$FareBase/receipts/payment/$failedPaymentId" $null $passToken
Add-Step "NEGATIVE 5 - no receipt exists for FAILED payment" GET "$FareBase/receipts/payment/$failedPaymentId" "" $r "HTTP 404" ($r.status -eq 404)

# ------------------------------------- 7. inter-service log extraction ------
Write-Head "7. Extracting inter-service log evidence"
$logOut = Join-Path $Ev "04-inter-service.log"
$found  = $false
foreach ($lf in @((Join-Path $Logs "fare.log"), (Join-Path $Logs "ride.log"))) {
	if (Test-Path $lf) {
		$found = $true
		$hits = Select-String -Path $lf -Pattern "RideManagementClient|GET /rides/|rides/\$|actualDistance|fetch|8082" -ErrorAction SilentlyContinue
		Add-Content -Path $logOut -Value "===== $lf =====" -Encoding UTF8
		$hits | ForEach-Object { Add-Content -Path $logOut -Value $_.Line -Encoding UTF8 }
	}
}
if ($found) { Write-Host "  wrote docs\evidence\04-inter-service.log" -ForegroundColor Green }
else        { Write-Host "  (logs not found - start services with Tee-Object to docs\evidence\logs\*.log)" -ForegroundColor Yellow }

# ---------------------------------------------------------- 8. summary ------
$passed  = @($Results | Where-Object Pass).Count
$total   = $Results.Count
$failed  = $total - $passed
$verdict = if ($failed -eq 0) { "ALL $total STEPS PASSED" } else { "$failed of $total FAILED" }

$rows = $Results | ForEach-Object {
	"| $($_.Id) | $($_.Title) | $($_.Expected) | $($_.Actual) | $(if ($_.Pass) { 'PASS' } else { '**FAIL**' }) | $($_.File) |"
}
$summaryMd = @"
# RideLink integrated workflow - evidence summary

- **Run at**: $RunStamp
- **System**: fare :8080, account :8081, ride :8082 (MongoDB :27017)
- **Result**: **$verdict**

| # | Step | Expected | Actual | Result | File |
|---|------|----------|--------|--------|------|
$($rows -join "`n")

## What this proves
- End-to-end workflow: register -> login -> estimate -> ride lifecycle -> finalize -> payment -> receipt
- Inter-service call #1: fare-payment fetched the ACTUAL distance (8.5 km) from
  ride-management during finalize (see 04-inter-service.log)
- Inter-service interaction #2: account-service issued the JWT that all services accepted
- Negative cases: 401 unauthenticated, 400 validation, 403 RBAC,
  CARD > LKR 50,000 declined with NO receipt (404)
- Fare rule evidence: 300 + 120 x km  (5.0 -> 900.00, 8.5 -> 1320.00)
"@
Set-Content -Path (Join-Path $Ev "00-summary.md") -Value $summaryMd -Encoding UTF8

Write-Head "RESULT: $verdict"
Write-Host "Evidence written to docs\evidence\ (00-summary.md + $($total) step files)"
exit $failed

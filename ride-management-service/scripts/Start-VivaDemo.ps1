param()

$ErrorActionPreference = 'Stop'
$serviceDirectory = Split-Path $PSScriptRoot -Parent
$listeners = [System.Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
if ($listeners | Where-Object Port -eq 8082) {
    throw 'Port 8082 is already in use. To restart your local Ride demo, run scripts/Stop-VivaDemo.ps1 first. Existing services are not stopped automatically.'
}

function ConvertTo-Base64Url([byte[]] $Bytes) {
    return [Convert]::ToBase64String($Bytes).TrimEnd('=').Replace('+', '-').Replace('/', '_')
}

# Local demo identity only. No Account Service integration is implied.
$keyBytes = New-Object byte[] 32
$random = [System.Security.Cryptography.RandomNumberGenerator]::Create()
try { $random.GetBytes($keyBytes) } finally { $random.Dispose() }
$expiresAt = [DateTimeOffset]::UtcNow.AddHours(8).ToUnixTimeSeconds()

function New-DemoToken([string] $Role, [string] $AccountId) {
    $header = ConvertTo-Base64Url ([Text.Encoding]::UTF8.GetBytes('{"alg":"HS256","typ":"JWT"}'))
    $claims = @{
        sub = ($AccountId.ToLowerInvariant() + '@viva.example.test')
        accountId = $AccountId
        role = $Role
        iat = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
        exp = $expiresAt
    } | ConvertTo-Json -Compress
    $payload = ConvertTo-Base64Url ([Text.Encoding]::UTF8.GetBytes($claims))
    $unsigned = $header + '.' + $payload
    $hmac = New-Object System.Security.Cryptography.HMACSHA256
    try {
        $hmac.Key = $keyBytes
        $signature = ConvertTo-Base64Url ($hmac.ComputeHash([Text.Encoding]::UTF8.GetBytes($unsigned)))
        return $unsigned + '.' + $signature
    } finally { $hmac.Dispose() }
}

$privateDirectory = Join-Path $serviceDirectory 'target/viva'
New-Item -ItemType Directory -Path $privateDirectory -Force | Out-Null
$environment = @{
    name = 'RideLink Viva (local only)'
    _postman_variable_scope = 'environment'
    values = @(
        @{ key = 'rideBaseUrl'; value = 'http://127.0.0.1:8082'; type = 'default'; enabled = $true }
        @{ key = 'passengerId'; value = 'P001'; type = 'default'; enabled = $true }
        @{ key = 'driverId'; value = 'D001'; type = 'default'; enabled = $true }
        @{ key = 'rideId'; value = ''; type = 'default'; enabled = $true }
        @{ key = 'passengerToken'; value = (New-DemoToken 'PASSENGER' 'P001'); type = 'secret'; enabled = $true }
        @{ key = 'adminToken'; value = (New-DemoToken 'ADMIN' 'ADMIN001'); type = 'secret'; enabled = $true }
        @{ key = 'driverToken'; value = (New-DemoToken 'DRIVER' 'A001'); type = 'secret'; enabled = $true }
    )
}
$environmentPath = Join-Path $privateDirectory 'RideLink.viva.postman_environment.json'
[IO.File]::WriteAllText($environmentPath, ($environment | ConvertTo-Json -Depth 10), (New-Object Text.UTF8Encoding($false)))

$oldSecret = $env:RIDELINK_JWT_SECRET
$oldPort = $env:RIDE_MANAGEMENT_SERVICE_PORT
try {
    $env:RIDELINK_JWT_SECRET = [Convert]::ToBase64String($keyBytes)
    $env:RIDE_MANAGEMENT_SERVICE_PORT = '8082'
    Write-Output 'Starting local viva demo. Swagger: http://localhost:8082/swagger-ui/index.html'
    Write-Output 'Private Postman environment: target/viva/RideLink.viva.postman_environment.json'
    Write-Output 'Tokens expire in 8 hours. Restart this script tomorrow and reimport the environment.'
    Push-Location $serviceDirectory
    try {
        & '.\mvnw.cmd' -o spring-boot:run '-Dspring-boot.run.arguments=--server.address=127.0.0.1'
        if ($LASTEXITCODE -ne 0) { throw ('Ride service exited with code ' + $LASTEXITCODE) }
    } finally { Pop-Location }
} finally {
    $env:RIDELINK_JWT_SECRET = $oldSecret
    $env:RIDE_MANAGEMENT_SERVICE_PORT = $oldPort
    [Array]::Clear($keyBytes, 0, $keyBytes.Length)
}

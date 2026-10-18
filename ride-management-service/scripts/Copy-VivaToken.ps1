param(
    [Parameter(Mandatory = $true)]
    [ValidateSet('PASSENGER', 'ADMIN', 'DRIVER')]
    [string] $Role
)

$ErrorActionPreference = 'Stop'
$environmentPath = Join-Path (Split-Path $PSScriptRoot -Parent) 'target/viva/RideLink.viva.postman_environment.json'
if (-not (Test-Path -LiteralPath $environmentPath)) {
    throw 'Run scripts/Start-VivaDemo.ps1 first.'
}
$environment = Get-Content -LiteralPath $environmentPath -Raw | ConvertFrom-Json
$name = $Role.ToLowerInvariant() + 'Token'
$token = ($environment.values | Where-Object key -eq $name).value
$payload = $token.Split('.')[1].Replace('-', '+').Replace('_', '/')
$payload = $payload.PadRight([int]([Math]::Ceiling($payload.Length / 4.0) * 4), '=')
$claims = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($payload)) | ConvertFrom-Json
if ($claims.exp -le [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()) {
    throw 'Demo token expired. Restart Start-VivaDemo.ps1 and reimport the private Postman environment.'
}
Set-Clipboard -Value $token
Write-Output ($Role + ' token copied. Swagger Authorize box-la paste pannunga. Token chat-la share panna vendaam.')

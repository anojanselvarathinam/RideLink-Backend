param()

$ErrorActionPreference = 'Stop'
$serviceDirectory = Split-Path $PSScriptRoot -Parent
$sockets = @([System.Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners() | Where-Object Port -eq 8082)
if ($sockets.Count -eq 0) {
    Write-Output 'Port 8082-la service running illai.'
    return
}
try {
    $listeners = @(Get-NetTCPConnection -State Listen -LocalPort 8082 -ErrorAction Stop)
} catch {
    throw 'Port 8082 open irukku; process identity inspect panna permission/access kidaikkala. Endha process-aiyum stop pannala.'
}
foreach ($listenerProcessId in @($listeners.OwningProcess | Select-Object -Unique)) {
    $process = Get-CimInstance Win32_Process -Filter ('ProcessId = ' + $listenerProcessId)
    if (-not $process -or $process.Name -notmatch '^java(w)?\.exe$' -or
        $process.CommandLine -notlike ('*' + $serviceDirectory + '*') -or
        $process.CommandLine -notlike '*com.ridelink.ride_management_service.RideManagementServiceApplication*') {
        throw 'Port 8082 process indha workspace Ride service-nu verify panna mudiyala. Stop pannala.'
    }
    Stop-Process -Id $listenerProcessId -ErrorAction Stop
    Write-Output 'Indha workspace Ride demo stopped. MongoDB matrum other services stop pannala.'
}

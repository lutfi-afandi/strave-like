# Feeds a fake GPS route into the running emulator, one fix per second.
# Usage: powershell -File tools/simulate_route.ps1 [-Laps 1] [-SpeedMps 4]
# Default: a ~1.1 km wobbly loop around Monas, Jakarta, at about 4:10 /km.
param(
    [int]$Laps = 1,
    [double]$SpeedMps = 4.0,
    [double]$CenterLat = -6.1754,
    [double]$CenterLon = 106.8272,
    [double]$RadiusM = 180
)

$adb = Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe"
$inv = [System.Globalization.CultureInfo]::InvariantCulture
$mPerDegLat = 111320.0
$mPerDegLon = 111320.0 * [Math]::Cos($CenterLat * [Math]::PI / 180)

$circumference = 2 * [Math]::PI * $RadiusM
$steps = [int]($circumference / $SpeedMps)

for ($lap = 0; $lap -lt $Laps; $lap++) {
    for ($i = 0; $i -le $steps; $i++) {
        $t = 2 * [Math]::PI * $i / $steps
        # Wobble the radius so the route looks hand-drawn rather than a perfect circle.
        $r = $RadiusM * (1 + 0.18 * [Math]::Sin(3 * $t) + 0.07 * [Math]::Cos(5 * $t))
        $lat = $CenterLat + ($r * [Math]::Sin($t)) / $mPerDegLat
        $lon = $CenterLon + ($r * [Math]::Cos($t)) / $mPerDegLon
        $alt = 12 + 6 * [Math]::Sin(2 * $t)
        & $adb emu geo fix $lon.ToString("F7", $inv) $lat.ToString("F7", $inv) $alt.ToString("F1", $inv) | Out-Null
        Start-Sleep -Milliseconds 1000
    }
}
Write-Output "Route finished: $Laps lap(s), $steps fixes per lap"

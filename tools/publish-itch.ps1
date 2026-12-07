<#
.SYNOPSIS
    Pushes NeuroOS and/or P.I.C.K.Y. Planner updates to itch.io using butler so
    itch.io Desktop App users automatically receive tiny delta background updates!

.EXAMPLE
    # First time only — opens itch.io in your browser to link your account:
    .\tools\butler\butler.exe login

    # Push NeuroOS Windows + Web to your itch.io page:
    .\tools\publish-itch.ps1 -Target neuroos -ItchSlug "yourusername/neuroos" -Version "1.0.4"

    # Push standalone P.I.C.K.Y. Planner Windows to its itch.io page:
    .\tools\publish-itch.ps1 -Target picky -ItchSlug "yourusername/picky-planner" -Version "1.0.0"
#>
param(
    [Parameter(Mandatory = $true)]
    [ValidateSet("neuroos", "picky")]
    [string]$Target,

    [Parameter(Mandatory = $true)]
    [string]$ItchSlug,

    [string]$Version = "",

    [switch]$SkipBuild
)

$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path -Parent $PSScriptRoot
$Butler   = Join-Path $PSScriptRoot "butler\butler.exe"
$BuildOut = "C:\Users\grice\gradle-builds\NeuroOS"

if (-not (Test-Path $Butler)) {
    Write-Host "Installing itch.io butler..." -ForegroundColor Cyan
    $butlerDir = Split-Path -Parent $Butler
    New-Item -ItemType Directory -Force -Path $butlerDir | Out-Null
    $bZip = Join-Path $butlerDir "butler.zip"
    & curl.exe -fsSL -o $bZip "https://broth.itch.zone/butler/windows-amd64/LATEST/archive/default"
    Expand-Archive -Path $bZip -DestinationPath $butlerDir -Force
    Remove-Item $bZip -Force
}

Write-Host "Using butler:" (& $Butler -V) -ForegroundColor Green

if ($Target -eq "neuroos") {
    if (-not $Version) { $Version = "1.0.4" }
    if (-not $SkipBuild) {
        Write-Host "Building NeuroOS Windows + Web..." -ForegroundColor Cyan
        Push-Location $RepoRoot
        .\gradlew.bat :desktopApp:createDistributable :webApp:jsBrowserDistribution
        Pop-Location
    }
    $winDir = Join-Path $BuildOut "desktopApp\compose\binaries\main\app\NeuroOS"
    $webDir = Join-Path $BuildOut "webApp\dist\js\productionExecutable"

    Write-Host "Pushing NeuroOS Windows -> $ItchSlug`:windows (v$Version)..." -ForegroundColor Yellow
    & $Butler push $winDir "$ItchSlug`:windows" --userversion $Version

    Write-Host "Pushing NeuroOS Web -> $ItchSlug`:html5 (v$Version)..." -ForegroundColor Yellow
    & $Butler push $webDir "$ItchSlug`:html5" --userversion $Version
}
elseif ($Target -eq "picky") {
    if (-not $Version) { $Version = "1.0.0" }
    if (-not $SkipBuild) {
        Write-Host "Building P.I.C.K.Y. Planner Windows..." -ForegroundColor Cyan
        Push-Location $RepoRoot
        .\gradlew.bat :pickyDesktopApp:createDistributable
        Pop-Location
    }
    $winDir = Join-Path $BuildOut "pickyDesktopApp\compose\binaries\main\app\PICKY-Planner"

    Write-Host "Pushing P.I.C.K.Y. Planner Windows -> $ItchSlug`:windows (v$Version)..." -ForegroundColor Yellow
    & $Butler push $winDir "$ItchSlug`:windows" --userversion $Version
}

Write-Host "Done! itch.io Desktop App users will receive this update automatically." -ForegroundColor Green

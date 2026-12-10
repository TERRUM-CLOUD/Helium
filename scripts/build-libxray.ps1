#requires -Version 5.1
$ErrorActionPreference = 'Stop'

$ProjectRoot = Split-Path -Parent $PSScriptRoot
$LibDir = Join-Path $ProjectRoot 'tools\libXray'
$AppLibs = Join-Path $ProjectRoot 'app\libs'
$Version = 'v26.11.9'

# Keep this script ASCII-only so it works in Windows PowerShell 5.1
# regardless of the active console code page.
if (-not (Get-Command git -ErrorAction SilentlyContinue)) {
    throw 'Git was not found. Install Git for Windows and reopen PowerShell.'
}
if (-not (Get-Command python -ErrorAction SilentlyContinue)) {
    throw 'Python 3 was not found. Install Python 3 and reopen PowerShell.'
}
if (-not (Get-Command go -ErrorAction SilentlyContinue)) {
    throw 'Go was not found. Install Go 1.26 or newer and reopen PowerShell.'
}

$GoVersion = (go version 2>&1 | Out-String).Trim()
if ($GoVersion -notmatch 'go1\.(2[6-9]|[3-9][0-9])') {
    throw "Go 1.26 or newer is required. Detected: $GoVersion"
}

if (-not $env:ANDROID_HOME) {
    $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
}
if (-not (Test-Path $env:ANDROID_HOME)) {
    throw "Android SDK was not found: $env:ANDROID_HOME. Install it from Android Studio > SDK Manager."
}

if (-not $env:ANDROID_NDK_HOME) {
    $NdkRoot = Join-Path $env:ANDROID_HOME 'ndk'
    if (-not (Test-Path $NdkRoot)) {
        throw "Android NDK folder was not found: $NdkRoot. Install NDK r30 from SDK Manager > SDK Tools."
    }
    $Ndk = Get-ChildItem -Path $NdkRoot -Directory |
        Where-Object { $_.Name -match '^30\.' } |
        Sort-Object Name -Descending |
        Select-Object -First 1
    if (-not $Ndk) {
        throw 'Android NDK r30 was not found. Install it from Android Studio > SDK Manager > SDK Tools.'
    }
    $env:ANDROID_NDK_HOME = $Ndk.FullName
}

if (-not (Test-Path $env:ANDROID_NDK_HOME)) {
    throw "ANDROID_NDK_HOME points to a missing folder: $env:ANDROID_NDK_HOME"
}

if (-not (Test-Path $LibDir)) {
    New-Item -ItemType Directory -Force -Path (Split-Path -Parent $LibDir) | Out-Null
    git clone --depth 1 --branch $Version https://github.com/XTLS/libXray.git $LibDir
    if ($LASTEXITCODE -ne 0) {
        throw 'Git clone failed. Check your internet connection and Git installation.'
    }
} elseif (-not (Test-Path (Join-Path $LibDir '.git'))) {
    throw "The folder exists but is not a Git repository: $LibDir. Rename or remove it, then run this script again."
} else {
    Write-Host "Using existing libXray source: $LibDir"
}

Push-Location $LibDir
try {
    Write-Host 'Building libXray Android AAR. This may take several minutes...' -ForegroundColor Cyan
    python build/main.py android
    if ($LASTEXITCODE -ne 0) {
        throw "libXray build failed with exit code $LASTEXITCODE. Review the build output above."
    }

    $Aar = Join-Path $LibDir 'libXray.aar'
    if (-not (Test-Path $Aar)) {
        throw "Build finished but libXray.aar was not found at: $Aar"
    }

    New-Item -ItemType Directory -Force -Path $AppLibs | Out-Null
    $Destination = Join-Path $AppLibs 'libXray.aar'
    Copy-Item $Aar $Destination -Force

    Write-Host "SUCCESS: libXray.aar copied to $Destination" -ForegroundColor Green
    Get-FileHash $Destination -Algorithm SHA256
} finally {
    Pop-Location
}

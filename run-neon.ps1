$ErrorActionPreference = "Continue"

Write-Host "=== PulseChat Neon Cloud Backend Launcher ===" -ForegroundColor Cyan
Write-Host "Paste your Neon connection string below (hidden for security) and press Enter." -ForegroundColor Gray
$secureConn = Read-Host -Prompt "Neon connection string (postgresql://...)" -AsSecureString
$bstr = [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($secureConn)
$raw = [System.Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr)
[System.Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)

$cleaned = $raw.Trim() -replace "^psql\s+", "" -replace "^['""]|['""]$", ""
if (-not ($cleaned -match "^postgres(ql)?://")) {
    Write-Host "Invalid connection string. It should start with postgresql:// (or psql 'postgresql://...')." -ForegroundColor Red
    exit 1
}

try {
    $uri = [System.Uri]$cleaned
    $parts = $uri.UserInfo -split ":", 2
    if ($parts.Length -lt 2 -or [string]::IsNullOrWhiteSpace($parts[0]) -or [string]::IsNullOrWhiteSpace($parts[1])) {
        throw "Missing username or password in URL"
    }
    $dbUser = [System.Uri]::UnescapeDataString($parts[0])
    $dbPass = [System.Uri]::UnescapeDataString($parts[1])
    $portPart = if ($uri.Port -gt 0) { ":" + $uri.Port } else { "" }
    $dbPath = $uri.AbsolutePath
    if ([string]::IsNullOrWhiteSpace($dbPath) -or $dbPath -eq "/") {
        $dbPath = "/neondb"
    }
    $jdbcUrl = "jdbc:postgresql://$($uri.Host)$portPart$($dbPath)?sslmode=require"
} catch {
    Write-Host "Could not parse Neon connection string: $($_.Exception.Message)" -ForegroundColor Red
    exit 1
}

$env:DB_URL = $jdbcUrl
$env:DB_USERNAME = $dbUser
$env:DB_PASSWORD = $dbPass
$env:REDIS_ENABLED = "false"

Write-Host "Connecting to Neon host '$($uri.Host)' and starting Spring Boot on http://localhost:8080 ..." -ForegroundColor Green
Set-Location "C:\Project\Chat-app\backend"
.\mvnw.cmd spring-boot:run

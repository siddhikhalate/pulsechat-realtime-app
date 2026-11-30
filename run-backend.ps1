$ErrorActionPreference = "Continue"

Write-Host "=== PulseChat Local Backend Launcher ===" -ForegroundColor Cyan
$securePwd = Read-Host -Prompt "Enter your local PostgreSQL (postgres) password" -AsSecureString
$bstr = [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePwd)
$plainPwd = [System.Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr)
[System.Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)

$psqlExe = "C:\Program Files\PostgreSQL\16\bin\psql.exe"
if (-not (Test-Path $psqlExe)) {
    Write-Host "ERROR: psql.exe not found at $psqlExe" -ForegroundColor Red
    exit 1
}

$env:PGPASSWORD = $plainPwd
Write-Host "Checking PostgreSQL connection and 'pulsechat' database..." -ForegroundColor Yellow
$exists = & $psqlExe -U postgres -h localhost -tAc "SELECT 1 FROM pg_database WHERE datname='pulsechat'" 2>&1
if ($LASTEXITCODE -ne 0) {
    Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
    Write-Host "PostgreSQL login failed:" -ForegroundColor Red
    Write-Host $exists
    exit 1
}

if (($exists | Out-String).Trim() -ne "1") {
    Write-Host "Creating database 'pulsechat'..." -ForegroundColor Yellow
    & $psqlExe -U postgres -h localhost -c "CREATE DATABASE pulsechat;"
    if ($LASTEXITCODE -ne 0) {
        Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
        Write-Host "Failed to create database 'pulsechat'." -ForegroundColor Red
        exit 1
    }
    Write-Host "Database 'pulsechat' created!" -ForegroundColor Green
} else {
    Write-Host "Database 'pulsechat' already exists." -ForegroundColor Green
}

Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
$env:DB_PASSWORD = $plainPwd
$env:REDIS_ENABLED = "false"

Write-Host "Starting Spring Boot backend on http://localhost:8080 ..." -ForegroundColor Cyan
Set-Location "C:\Project\Chat-app\backend"
.\mvnw.cmd spring-boot:run

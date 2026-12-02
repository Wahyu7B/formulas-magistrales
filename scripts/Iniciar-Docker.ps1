$ErrorActionPreference = 'Stop'
$compose = Join-Path (Split-Path -Parent $PSScriptRoot) 'compose.yaml'

$env:WEB_PORT = '4203'
$env:FRONTEND_ORIGIN = 'http://localhost:4203'
$env:ADMIN_INICIAL_USUARIO = 'admin'

do {
    $claveDb = Read-Host 'Clave de PostgreSQL de Docker (usa la misma si ya creaste la base)' -AsSecureString
    $env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', $claveDb).Password
} until (-not [string]::IsNullOrWhiteSpace($env:DB_PASSWORD))

do {
    $claveWeb = Read-Host 'Clave web de admin (12 a 72 caracteres ASCII)' -AsSecureString
    $env:ADMIN_INICIAL_CLAVE = [System.Net.NetworkCredential]::new('', $claveWeb).Password
    $bytesClave = [Text.Encoding]::UTF8.GetByteCount($env:ADMIN_INICIAL_CLAVE)
    if ($bytesClave -lt 12 -or $bytesClave -gt 72 -or [string]::IsNullOrWhiteSpace($env:ADMIN_INICIAL_CLAVE)) {
        Write-Host 'Ingresa una clave de 12 a 72 bytes.'
        continue
    }
    break
} while ($true)

$bytesJwt = New-Object byte[] 32
$rngJwt = [System.Security.Cryptography.RandomNumberGenerator]::Create()
try { $rngJwt.GetBytes($bytesJwt) } finally { $rngJwt.Dispose() }
$env:JWT_SECRET = [Convert]::ToBase64String($bytesJwt)

& docker compose -f $compose -p formulas-magistrales up --build -d
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& docker compose -f $compose -p formulas-magistrales ps
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Write-Host 'Abre http://localhost:4203 e inicia sesion como admin.'

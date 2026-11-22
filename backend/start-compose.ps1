$ErrorActionPreference = 'Stop'
$Root = Split-Path -Parent $PSScriptRoot
Push-Location $Root
try {
    if (-not (Test-Path '.env')) {
        $Random = [System.Security.Cryptography.RandomNumberGenerator]::Create()
        try {
            $DbBytes = New-Object byte[] 24
            $JwtBytes = New-Object byte[] 32
            $AdminBytes = New-Object byte[] 18
            $Random.GetBytes($DbBytes)
            $Random.GetBytes($JwtBytes)
            $Random.GetBytes($AdminBytes)
            $DbPassword = [BitConverter]::ToString($DbBytes).Replace('-', '')
            $JwtSecret = [Convert]::ToBase64String($JwtBytes)
            $AdminPassword = 'Aa1!' + [BitConverter]::ToString($AdminBytes).Replace('-', '')
            $Settings = [IO.File]::ReadAllText((Join-Path $Root '.env.example'))
            $Settings = $Settings -replace '(?m)^POSTGRES_PASSWORD=.*', "POSTGRES_PASSWORD=$DbPassword"
            $Settings = $Settings -replace '(?m)^JWT_SECRET_BASE64=.*', "JWT_SECRET_BASE64=$JwtSecret"
            $Settings = $Settings -replace '(?m)^BOOTSTRAP_ADMIN_PASSWORD=.*', "BOOTSTRAP_ADMIN_PASSWORD=$AdminPassword"
            [IO.File]::WriteAllText((Join-Path $Root '.env'), $Settings, [System.Text.UTF8Encoding]::new($false))
            Write-Host 'Created .env. The temporary password is in BOOTSTRAP_ADMIN_PASSWORD.'
        } finally {
            $Random.Dispose()
        }
    }
    docker compose --env-file .env -f backend/docker-compose.yml up -d --build --wait
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
} finally {
    Pop-Location
}

$ErrorActionPreference = 'Stop'
$raizProjeto = Split-Path $PSScriptRoot -Parent
$arquivoEnv = Join-Path $raizProjeto '.env'
if (Test-Path $arquivoEnv) { Write-Host '.env já existe e foi preservado.'; return }
function New-OrquestraSecret {
    $bytes = New-Object byte[] 24
    $gerador = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $gerador.GetBytes($bytes) } finally { $gerador.Dispose() }
    return [Convert]::ToBase64String($bytes)
}
$linhas = @(
    "DB_PASSWORD=$(New-OrquestraSecret)"
    "ADMIN_PASSWORD=$(New-OrquestraSecret)"
    "OPERATOR_PASSWORD=$(New-OrquestraSecret)"
    "VIEWER_PASSWORD=$(New-OrquestraSecret)"
    'WEB_PORT=8090'
    'APP_SEED_DEMO=true'
    'AI_PROVIDER=rules'
    'OLLAMA_MODEL=qwen2.5:3b'
    'OLLAMA_BASE_URL=http://host.docker.internal:11434'
    'OLLAMA_TIMEOUT_SECONDS=25'
)
[IO.File]::WriteAllLines($arquivoEnv, $linhas, (New-Object Text.UTF8Encoding($false)))
Write-Host 'Configuração criada em .env com senhas aleatórias. Não compartilhe esse arquivo.' -ForegroundColor Green

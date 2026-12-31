$ErrorActionPreference = 'Stop'
$raizProjeto = Split-Path $PSScriptRoot -Parent
if (-not (Get-Command java -ErrorAction SilentlyContinue)) { throw 'Java 21 é necessário.' }
if (-not (Get-Command npm.cmd -ErrorAction SilentlyContinue)) { throw 'Node.js 22.12+ é necessário para compilar a interface.' }
Push-Location (Join-Path $raizProjeto 'frontend')
try {
    & npm.cmd ci --no-audit --no-fund
    if ($LASTEXITCODE -ne 0) { throw 'Falha na instalação do frontend.' }
    & npm.cmd test
    if ($LASTEXITCODE -ne 0) { throw 'Testes do frontend falharam.' }
    & npm.cmd run build
    if ($LASTEXITCODE -ne 0) { throw 'Compilação do frontend falhou.' }
} finally { Pop-Location }
$destinoWeb = Join-Path $raizProjeto 'backend/src/main/resources/static'
if (Test-Path $destinoWeb) { Remove-Item $destinoWeb -Recurse -Force }
New-Item $destinoWeb -ItemType Directory -Force | Out-Null
Copy-Item (Join-Path $raizProjeto 'frontend/dist/*') $destinoWeb -Recurse -Force
Push-Location (Join-Path $raizProjeto 'backend')
try {
    & .\mvnw.cmd -B verify
    if ($LASTEXITCODE -ne 0) { throw 'Compilação ou testes do backend falharam.' }
} finally { Pop-Location }
New-Item (Join-Path $raizProjeto 'releases') -ItemType Directory -Force | Out-Null
Copy-Item (Join-Path $raizProjeto 'backend/target/orquestralog-0.2.0.jar') (Join-Path $raizProjeto 'releases/orquestralog-0.2.0.jar') -Force
Write-Host 'Compilação concluída. Execute: .\Iniciar-OrquestraLog.ps1' -ForegroundColor Green

param(
    [ValidateSet('Local', 'Docker')][string]$Modo = 'Local',
    [ValidateRange(1024, 65535)][int]$Porta = 8090,
    [switch]$Ollama,
    [string]$Modelo = 'qwen2.5:3b'
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$raizProjeto = $PSScriptRoot
Push-Location $raizProjeto
try {
    if ($Modo -eq 'Docker') {
        if (-not (Get-Command docker -ErrorAction SilentlyContinue)) { throw 'Instale e inicie o Docker Desktop antes de executar neste modo.' }
        & docker info --format '{{.ServerVersion}}'
        if ($LASTEXITCODE -ne 0) { throw 'O Docker não está pronto. Abra o Docker Desktop e aguarde.' }
        if (-not (Test-Path '.env')) { & (Join-Path $raizProjeto 'scripts/Configurar-Ambiente.ps1') }
        $portaAnterior = $env:WEB_PORT
        $provedorAnterior = $env:AI_PROVIDER
        $modeloAnterior = $env:OLLAMA_MODEL
        try {
            $env:WEB_PORT = [string]$Porta
            if ($Ollama) { $env:AI_PROVIDER = 'ollama'; $env:OLLAMA_MODEL = $Modelo }
            & docker compose up --build -d
            if ($LASTEXITCODE -ne 0) { throw 'Falha ao iniciar. Consulte: docker compose logs --tail 100 app' }
        } finally {
            $env:WEB_PORT = $portaAnterior
            $env:AI_PROVIDER = $provedorAnterior
            $env:OLLAMA_MODEL = $modeloAnterior
        }
        Write-Host "OrquestraLog iniciando em http://localhost:$Porta" -ForegroundColor Green
        Write-Host 'Senhas: arquivo .env. A primeira compilação pode levar alguns minutos.'
        Write-Host 'Para acompanhar: docker compose logs -f app'
    } else {
        if (-not (Get-Command java -ErrorAction SilentlyContinue)) { throw 'Instale o Java 21 ou superior e confirme: java --version' }
        $jar = Join-Path $raizProjeto 'releases/orquestralog-0.1.0.jar'
        if (-not (Test-Path $jar)) { throw 'JAR não encontrado. Execute: .\scripts\Build-OrquestraLog.ps1' }
        Write-Host "OrquestraLog local: http://localhost:$Porta" -ForegroundColor Green
        Write-Host 'Perfil demo: admin / Orquestra@Local2026. Dados fictícios; acesso somente neste computador.'
        Write-Host 'Aguarde a mensagem Started OrquestraLogApplication. Para parar: Ctrl+C.'
        $provedorAnterior = $env:AI_PROVIDER
        $modeloAnterior = $env:OLLAMA_MODEL
        try {
            if ($Ollama) { $env:AI_PROVIDER = 'ollama'; $env:OLLAMA_MODEL = $Modelo }
            & java -Xms128m -Xmx768m -jar $jar '--spring.profiles.active=demo' '--server.address=127.0.0.1' "--server.port=$Porta"
            if ($LASTEXITCODE -ne 0) { throw 'A aplicação encerrou com erro. Confira a mensagem acima e se a porta está disponível.' }
        } finally {
            $env:AI_PROVIDER = $provedorAnterior
            $env:OLLAMA_MODEL = $modeloAnterior
        }
    }
} finally { Pop-Location }

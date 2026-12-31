param(
    [ValidateSet('Local', 'PostgreSQL', 'Docker')][string]$Modo = 'Local',
    [ValidateRange(1024, 65535)][int]$Porta = 8090,
    [switch]$Ollama,
    [string]$Modelo = 'qwen2.5:3b',
    [switch]$RecuperacaoPendentes
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$raizProjeto = $PSScriptRoot
Push-Location $raizProjeto
try {
    $provedorAnterior = $env:AI_PROVIDER
    $modeloAnterior = $env:OLLAMA_MODEL
    $recuperacaoAnterior = $env:APP_TRACKING_RECOVERY_ENABLED
    try {
        if ($Ollama) { $env:AI_PROVIDER = 'ollama'; $env:OLLAMA_MODEL = $Modelo }
        if ($Modo -eq 'Docker') {
            if (-not (Get-Command docker -ErrorAction SilentlyContinue)) { throw 'Instale e inicie o Docker Desktop antes de executar neste modo.' }
            & docker info --format '{{.ServerVersion}}'
            if ($LASTEXITCODE -ne 0) { throw 'O Docker não está pronto. Abra o Docker Desktop e aguarde.' }
            if (-not (Test-Path '.env')) { & (Join-Path $raizProjeto 'scripts/Configurar-Ambiente.ps1') }
            $portaAnterior = $env:WEB_PORT
            try {
                $env:WEB_PORT = [string]$Porta
                if ($RecuperacaoPendentes) { $env:APP_TRACKING_RECOVERY_ENABLED = 'true' }
                & docker compose up --build -d
                if ($LASTEXITCODE -ne 0) { throw 'Falha ao iniciar. Consulte: docker compose logs --tail 100 app' }
            } finally { $env:WEB_PORT = $portaAnterior }
            Write-Host "OrquestraLog iniciando em http://localhost:$Porta" -ForegroundColor Green
            Write-Host 'Senhas: arquivo .env. Para acompanhar: docker compose logs -f app'
        } else {
            if (-not (Get-Command java -ErrorAction SilentlyContinue)) { throw 'Java 21 é necessário. Confira: java --version' }
            $jar = Join-Path $raizProjeto 'releases/orquestralog-0.2.1.jar'
            if (-not (Test-Path $jar)) { throw 'JAR não encontrado. Execute: .\scripts\Build-OrquestraLog.ps1' }
            if ($Modo -eq 'PostgreSQL' -and -not (Test-Path '.env')) { throw 'Configure o .env com as credenciais do PostgreSQL e da aplicação.' }
            $sonda = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, $Porta)
            try { $sonda.Start() }
            catch { throw "Porta $Porta indisponível. Encerre a instância anterior ou escolha outra com -Porta." }
            finally { $sonda.Stop() }
            $argumentosJava = @('-Xms128m', '-Xmx768m', '-jar', $jar, '--server.address=127.0.0.1', "--server.port=$Porta")
            if ($Modo -eq 'Local') { $argumentosJava += '--spring.profiles.active=demo' }
            if ($RecuperacaoPendentes) { $argumentosJava += '--app.tracking.recovery.enabled=true' }
            Write-Host "OrquestraLog $Modo em http://localhost:$Porta" -ForegroundColor Green
            Write-Host 'Use as senhas do .env, quando existente. Aguarde Started OrquestraLogApplication. Para parar: Ctrl+C.'
            & java @argumentosJava
            if ($LASTEXITCODE -ne 0) { throw 'A aplicação encerrou com erro. Confira as mensagens acima.' }
        }
    } finally {
        $env:AI_PROVIDER = $provedorAnterior
        $env:OLLAMA_MODEL = $modeloAnterior
        $env:APP_TRACKING_RECOVERY_ENABLED = $recuperacaoAnterior
    }
} finally { Pop-Location }

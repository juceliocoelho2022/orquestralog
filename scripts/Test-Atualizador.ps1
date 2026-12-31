#Requires -Version 7.0
param([string]$BaseRef = '53fc651c7a0f26ac4da77f14429c15d7e3ffe9f2')
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$raiz = Split-Path $PSScriptRoot -Parent
$instalador = Join-Path $PSScriptRoot 'Atualizar-OrquestraLog-v0.2.1.ps1'
foreach ($arquivo in (Get-ChildItem $raiz -Filter '*.ps1' -File -Recurse | Where-Object { $_.FullName -notmatch '[\\/](node_modules|backups|target|\.git)[\\/]' })) {
    $tokens = $null; $erros = $null
    [Management.Automation.Language.Parser]::ParseFile($arquivo.FullName, [ref]$tokens, [ref]$erros) | Out-Null
    if ($erros.Count -gt 0) { throw "Falha de sintaxe em $($arquivo.Name): $($erros[0].Message)" }
}
$fixture = Join-Path ([IO.Path]::GetTempPath()) ('orquestralog-native-' + [guid]::NewGuid().ToString('N'))
& git -C $raiz worktree add --detach $fixture $BaseRef
if ($LASTEXITCODE -ne 0) { throw 'Não foi possível preparar a base de teste.' }
$caminhoAnterior = $env:PATH
$capturaAnterior = $env:ORQUESTRALOG_TEST_ARGS_FILE
try {
    $envFile = Join-Path $fixture '.env'
    [IO.File]::WriteAllText($envFile, "DB_PASSWORD=fixture-only-database`nADMIN_PASSWORD=fixture-only-admin`nOPERATOR_PASSWORD=fixture-only-operator`nVIEWER_PASSWORD=fixture-only-viewer`n")
    New-Item -ItemType Directory (Join-Path $fixture 'data') -Force | Out-Null
    $sentinela = Join-Path $fixture 'data/preservar.txt'
    [IO.File]::WriteAllText($sentinela, 'existing-data-sentinel')
    $config = Join-Path $fixture 'backend/src/main/resources/application.yml'
    $yaml = [IO.File]::ReadAllText($config).Replace("`r`n", "`n").Replace("spring:`n", "spring:`n  config:`n    import: `"optional:file:./.env[.properties]`"`n")
    [IO.File]::WriteAllText($config, $yaml + "`n# configuração local preservada`n")
    $envHash = (Get-FileHash $envFile -Algorithm SHA256).Hash
    & $instalador -Projeto $fixture
    & $instalador -Projeto $fixture
    if ((Get-FileHash $envFile -Algorithm SHA256).Hash -ne $envHash) { throw '.env foi alterado.' }
    if ([IO.File]::ReadAllText($sentinela) -ne 'existing-data-sentinel') { throw 'Dados foram alterados.' }
    if (-not [IO.File]::ReadAllText($config).Contains('# configuração local preservada')) { throw 'Configuração local perdida.' }
    if ([regex]::Matches([IO.File]::ReadAllText($config), '(?m)^  tracking:').Count -ne 1) { throw 'Atualização YAML duplicada.' }
    $fakeBin = Join-Path $fixture '.test-bin'
    New-Item -ItemType Directory $fakeBin -Force | Out-Null
    [IO.File]::WriteAllText((Join-Path $fakeBin 'java.cmd'), "@echo off`r`necho %* > `"%ORQUESTRALOG_TEST_ARGS_FILE%`"`r`nexit /b 0`r`n")
    $env:PATH = $fakeBin + [IO.Path]::PathSeparator + $caminhoAnterior
    $env:ORQUESTRALOG_TEST_ARGS_FILE = Join-Path $fixture 'captured-args.txt'
    New-Item -ItemType File (Join-Path $fixture 'releases/orquestralog-0.2.1.jar') -Force | Out-Null
    $sonda = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, 0)
    $sonda.Start(); $portaTeste = $sonda.LocalEndpoint.Port; $sonda.Stop()
    & (Join-Path $fixture 'Iniciar-OrquestraLog.ps1') -Modo PostgreSQL -Porta $portaTeste -RecuperacaoPendentes
    $argumentosCapturados = [IO.File]::ReadAllText($env:ORQUESTRALOG_TEST_ARGS_FILE)
    if ($argumentosCapturados -match 'spring.profiles.active=demo' -or $argumentosCapturados -notmatch 'app.tracking.recovery.enabled=true') { throw 'Modo PostgreSQL ou recuperação incorretos.' }
    & (Join-Path $fixture 'Iniciar-OrquestraLog.ps1') -Modo Local -Porta $portaTeste
    if ([IO.File]::ReadAllText($env:ORQUESTRALOG_TEST_ARGS_FILE) -notmatch 'spring.profiles.active=demo') { throw 'Modo Local perdeu o perfil demo.' }
    $sonda = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, $portaTeste)
    $sonda.Start()
    try {
        $recusouPorta = $false
        try { & (Join-Path $fixture 'Iniciar-OrquestraLog.ps1') -Modo PostgreSQL -Porta $portaTeste } catch { $recusouPorta = $_.Exception.Message -match 'Porta' }
        if (-not $recusouPorta -or -not $sonda.Server.IsBound) { throw 'Porta ocupada não foi tratada corretamente.' }
    } finally { $sonda.Stop() }
    $personalizado = Join-Path $fixture 'backend/src/main/java/com/orquestralog/TrackingRecoveryJob.java'
    [IO.File]::AppendAllText($personalizado, "`n// alteração local do usuário`n")
    $hashPersonalizado = (Get-FileHash $personalizado -Algorithm SHA256).Hash
    $recusou = $false
    try { & $instalador -Projeto $fixture } catch { $recusou = $true }
    if (-not $recusou -or (Get-FileHash $personalizado -Algorithm SHA256).Hash -ne $hashPersonalizado) { throw 'Alteração local não foi protegida.' }
    Write-Host 'VALIDADO: sintaxe, instalação, reaplicação, preservação, conflito local, modos e porta ocupada.'
} finally {
    $env:PATH = $caminhoAnterior
    $env:ORQUESTRALOG_TEST_ARGS_FILE = $capturaAnterior
    & git -C $raiz worktree remove --force $fixture
}

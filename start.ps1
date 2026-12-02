# Telegram Course Platform - Inicializador PowerShell
# Executa Backend e Frontend e abre a interface no navegador

Write-Host "========================================================" -ForegroundColor Cyan
Write-Host "  Telegram Course Platform - Inicializador Rápido (PS)  " -ForegroundColor Cyan
Write-Host "========================================================" -ForegroundColor Cyan
Write-Host ""

$rootDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendDir = Join-Path $rootDir 'backend'
$frontendDir = Join-Path $rootDir 'frontend'
$mediaStorageDir = if ($env:MEDIA_STORAGE_PATH) { $env:MEDIA_STORAGE_PATH } else { Join-Path $rootDir 'media-storage' }
$tdlibSessionDir = if ($env:TDLIB_SESSION_PATH) { $env:TDLIB_SESSION_PATH } else { Join-Path $rootDir '.tdlib-session' }

if (-not (Get-Command java -ErrorAction SilentlyContinue)) {
    Write-Host "[ERRO] Java 25+ não encontrado no PATH." -ForegroundColor Red
    pause
    exit 1
}

if (-not (Get-Command npm -ErrorAction SilentlyContinue)) {
    Write-Host "[ERRO] Node.js/npm não encontrado no PATH." -ForegroundColor Red
    pause
    exit 1
}

if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    Write-Host "[ERRO] Maven não encontrado no PATH." -ForegroundColor Red
    pause
    exit 1
}

Write-Host "[1/3] Iniciando Backend Spring Boot na porta 8080..." -ForegroundColor Green
Write-Host "      Mídias: $mediaStorageDir" -ForegroundColor Gray
Write-Host "      Sessão Telegram: $tdlibSessionDir" -ForegroundColor Gray

$previousMediaStoragePath = $env:MEDIA_STORAGE_PATH
$previousTdlibSessionPath = $env:TDLIB_SESSION_PATH
try {
    $env:MEDIA_STORAGE_PATH = $mediaStorageDir
    $env:TDLIB_SESSION_PATH = $tdlibSessionDir
    Start-Process -FilePath 'powershell.exe' `
        -WorkingDirectory $backendDir `
        -ArgumentList @('-NoExit', '-Command', "Write-Host '--- Iniciando Backend ---' -ForegroundColor Cyan; mvn spring-boot:run")
} finally {
    if ($null -eq $previousMediaStoragePath) { Remove-Item Env:MEDIA_STORAGE_PATH -ErrorAction SilentlyContinue }
    else { $env:MEDIA_STORAGE_PATH = $previousMediaStoragePath }
    if ($null -eq $previousTdlibSessionPath) { Remove-Item Env:TDLIB_SESSION_PATH -ErrorAction SilentlyContinue }
    else { $env:TDLIB_SESSION_PATH = $previousTdlibSessionPath }
}

Write-Host "[2/3] Iniciando Frontend Angular na porta 4200..." -ForegroundColor Green
Start-Process -FilePath 'powershell.exe' `
    -WorkingDirectory $frontendDir `
    -ArgumentList @('-NoExit', '-Command', "Write-Host '--- Iniciando Frontend ---' -ForegroundColor Cyan; npm start")

Write-Host "[3/3] Aguardando 10 segundos para inicialização dos servidores..." -ForegroundColor Yellow
Start-Sleep -Seconds 10

Write-Host "Abrindo navegador em http://localhost:4200..." -ForegroundColor Cyan
Start-Process 'http://localhost:4200'

Write-Host ""
Write-Host "Serviços iniciados. Confira as janelas Backend e Frontend para erros de inicialização." -ForegroundColor Green
Write-Host "Para encerrar, feche as duas janelas de serviço." -ForegroundColor Gray

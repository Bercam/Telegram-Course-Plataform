# Telegram Course Platform - Inicializador PowerShell
# Executa Backend e Frontend e abre a interface no navegador

Write-Host "========================================================" -ForegroundColor Cyan
Write-Host "  Telegram Course Platform - Inicializador Rápido (PS)  " -ForegroundColor Cyan
Write-Host "========================================================" -ForegroundColor Cyan
Write-Host ""

$rootDir = Split-Path -Parent $MyInvocation.MyCommand.Path

# 1. Verifica Java
if (-not (Get-Command java -ErrorAction SilentlyContinue)) {
    Write-Host "[ERRO] Java 25+ não encontrado no PATH." -ForegroundColor Red
    pause
    exit 1
}

# 2. Verifica Node / npm
if (-not (Get-Command npm -ErrorAction SilentlyContinue)) {
    Write-Host "[ERRO] Node.js/npm não encontrado no PATH." -ForegroundColor Red
    pause
    exit 1
}

Write-Host "[1/3] Iniciando Backend Spring Boot na porta 8080..." -ForegroundColor Green
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$rootDir\backend'; Write-Host '--- Iniciando Backend ---' -ForegroundColor Cyan; mvn spring-boot:run"

Write-Host "[2/3] Iniciando Frontend Angular na porta 4200..." -ForegroundColor Green
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$rootDir\frontend'; Write-Host '--- Iniciando Frontend ---' -ForegroundColor Cyan; npm start"

Write-Host "[3/3] Aguardando 10 segundos para inicialização dos servidores..." -ForegroundColor Yellow
Start-Sleep -Seconds 10

Write-Host "Abrindo navegador em http://localhost:4200..." -ForegroundColor Cyan
Start-Process "http://localhost:4200"

Write-Host ""
Write-Host "Serviços iniciados com sucesso!" -ForegroundColor Green
Write-Host "Para encerrar, feche as janelas do Backend e do Frontend." -ForegroundColor Gray

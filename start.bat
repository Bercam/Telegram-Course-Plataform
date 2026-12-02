@echo off
chcp 65001 > nul
setlocal
if not defined MEDIA_STORAGE_PATH set "MEDIA_STORAGE_PATH=%~dp0media-storage"
if not defined TDLIB_SESSION_PATH set "TDLIB_SESSION_PATH=%~dp0.tdlib-session"
title Telegram Course Platform - Inicializador

echo ========================================================
echo   Telegram Course Platform - Inicializador Rápido
echo ========================================================
echo.

:: Verificar se Java está instalado
where java >nul 2>nul
if %ERRORLEVEL% neq 0 (
    echo [ERRO] Java não foi encontrado no PATH. Por favor, instale o Java 25 ou superior.
    pause
    exit /b 1
)

:: Verificar se Node/npm está instalado
where npm >nul 2>nul
if %ERRORLEVEL% neq 0 (
    echo [ERRO] Node.js/npm não foi encontrado no PATH. Por favor, instale o Node.js v18+.
    pause
    exit /b 1
)

echo [1/3] Iniciando Backend Spring Boot (porta 8080)...
start "Backend - Telegram Course Platform" cmd /k "cd /d %~dp0backend && mvn spring-boot:run"

echo [2/3] Iniciando Frontend Angular (porta 4200)...
start "Frontend - Telegram Course Platform" cmd /k "cd /d %~dp0frontend && npm start"

echo [3/3] Aguardando inicialização dos serviços e abrindo navegador...
echo.
echo O backend estará disponível em: http://127.0.0.1:8080/api/v1
echo A interface web estará disponível em: http://localhost:4200
echo.
echo Aguardando 10 segundos antes de abrir o navegador...
timeout /t 10 /nobreak > nul

start http://localhost:4200

echo.
echo ========================================================
echo   Aplicação iniciada com sucesso!
echo   Pressione qualquer tecla para fechar esta janela.
echo   (As janelas do Backend e Frontend continuarão rodando)
echo ========================================================
pause > nul

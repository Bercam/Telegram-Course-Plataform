@echo off
chcp 65001 > nul
title Telegram Course Platform - Parar Serviços

echo ========================================================
echo   Encerrando processos na porta 8080 e 4200
echo ========================================================
echo.

:: Localizar e encerrar porta 8080 (backend)
for /f "tokens=5" %%a in ('netstat -aon ^| findstr :8080 ^| findstr LISTENING') do (
    echo Encerrando processo Backend na porta 8080 (PID: %%a)...
    taskkill /F /PID %%a >nul 2>&1
)

:: Localizar e encerrar porta 4200 (frontend)
for /f "tokens=5" %%a in ('netstat -aon ^| findstr :4200 ^| findstr LISTENING') do (
    echo Encerrando processo Frontend na porta 4200 (PID: %%a)...
    taskkill /F /PID %%a >nul 2>&1
)

echo.
echo Processos encerrados com sucesso.
pause

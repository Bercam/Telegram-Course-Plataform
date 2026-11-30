@echo off
chcp 65001 > nul
title Telegram Course Platform - Apenas Frontend

echo ========================================================
echo   Iniciando Servidor da Interface (Frontend Angular)
echo ========================================================
echo.

cd /d %~dp0frontend
echo Rodando 'npm start' na porta 4200...
start "" http://localhost:4200
npm start

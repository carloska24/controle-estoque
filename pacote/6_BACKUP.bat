@echo off
rem ============================================================
rem  6_BACKUP.bat - faz o backup do banco e das fotos agora
rem ============================================================
chcp 65001 >nul
title Backup - Controle de Estoque SMT
cd /d "%~dp0"

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0instalador\backup.ps1"
set "CODIGO=%errorlevel%"

echo.
pause
exit /b %CODIGO%

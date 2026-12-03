@echo off
rem ============================================================
rem  4_ENDERECO.bat - mostra o endereco do sistema e o QR code do celular
rem ============================================================
chcp 65001 >nul
title Endereco - Controle de Estoque SMT
cd /d "%~dp0"

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0instalador\endereco.ps1"
set "CODIGO=%errorlevel%"

echo.
pause
exit /b %CODIGO%

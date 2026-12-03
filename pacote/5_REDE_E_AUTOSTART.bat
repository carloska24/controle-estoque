@echo off
rem ============================================================
rem  5_REDE_E_AUTOSTART.bat - libera o acesso pela rede/celular (firewall)
rem  e liga o sistema sozinho quando o Windows inicia. Rodar UMA vez.
rem ============================================================
chcp 65001 >nul
title Rede e inicio automatico - Controle de Estoque SMT
cd /d "%~dp0"

net session >nul 2>&1
if errorlevel 1 (
  echo Pedindo permissao de administrador...
  powershell -NoProfile -Command "Start-Process -FilePath '%~f0' -Verb RunAs"
  exit /b
)

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0instalador\rede.ps1"
set "CODIGO=%errorlevel%"

echo.
pause
exit /b %CODIGO%

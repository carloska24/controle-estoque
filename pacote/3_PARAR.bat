@echo off
rem ============================================================
rem  3_PARAR.bat - desliga o Estoque SMT (os dados ficam guardados)
rem ============================================================
chcp 65001 >nul
title Parar - Controle de Estoque SMT
cd /d "%~dp0"

net session >nul 2>&1
if errorlevel 1 (
  echo Pedindo permissao de administrador...
  powershell -NoProfile -Command "Start-Process -FilePath '%~f0' -Verb RunAs"
  exit /b
)

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0instalador\parar.ps1"
set "CODIGO=%errorlevel%"

echo.
pause
exit /b %CODIGO%

@echo off
rem ============================================================
rem  1_INSTALAR.bat - instala o Estoque SMT (rodar UMA vez)
rem  Clique duas vezes. Se o Windows pedir permissao, clique em Sim.
rem ============================================================
chcp 65001 >nul
title Instalar - Controle de Estoque SMT
cd /d "%~dp0"

rem --- precisa de permissao de administrador (cria regras no Windows) ---
net session >nul 2>&1
if errorlevel 1 (
  echo Pedindo permissao de administrador...
  powershell -NoProfile -Command "Start-Process -FilePath '%~f0' -Verb RunAs"
  exit /b
)

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0instalador\instalar.ps1"
set "CODIGO=%errorlevel%"

echo.
pause
exit /b %CODIGO%

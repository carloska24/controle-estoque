@echo off
rem ============================================================
rem  7_ATUALIZAR.bat - instala uma versao nova (copie o estoque.jar para a pasta atualizacao)
rem ============================================================
chcp 65001 >nul
title Atualizar - Controle de Estoque SMT
cd /d "%~dp0"

net session >nul 2>&1
if errorlevel 1 (
  echo Pedindo permissao de administrador...
  powershell -NoProfile -Command "Start-Process -FilePath '%~f0' -Verb RunAs"
  exit /b
)

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0instalador\atualizar.ps1"
set "CODIGO=%errorlevel%"

echo.
pause
exit /b %CODIGO%

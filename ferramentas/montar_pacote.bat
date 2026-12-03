@echo off
rem ============================================================
rem  montar_pacote.bat - gera o ZIP para entregar ao tecnico (roda no PC de desenvolvimento)
rem  Uso:  montar_pacote.bat            (roda os testes e gera o ZIP)
rem        montar_pacote.bat -SemTestes (pula os testes)
rem ============================================================
chcp 65001 >nul
title Montar pacote - Controle de Estoque SMT
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0montar_pacote.ps1" %*
set "CODIGO=%errorlevel%"
echo.
pause
exit /b %CODIGO%

@echo off
chcp 65001 >nul
setlocal
title Instalar banco de dados - Estoque SMT

rem --- Localiza o psql.exe do PostgreSQL instalado ---
set "PSQL="
for /d %%D in ("C:\Program Files\PostgreSQL\*") do if exist "%%D\bin\psql.exe" set "PSQL=%%D\bin\psql.exe"
if not defined PSQL (
  echo PostgreSQL nao encontrado em C:\Program Files\PostgreSQL
  pause
  exit /b 1
)

rem --- Confere se o schema.sql esta na mesma pasta deste arquivo ---
if not exist "%~dp0schema.sql" (
  echo Coloque o arquivo schema.sql na mesma pasta deste .bat e execute de novo.
  pause
  exit /b 1
)

set "PGUSER="
set /p PGUSER=Usuario do PostgreSQL [postgres]:
if "%PGUSER%"=="" set "PGUSER=postgres"

rem --- Monta o script: cria o banco, conecta nele e executa o schema ---
set "D=%~dp0"
set "D=%D:\=/%"
set "SETUP=%TEMP%\setup_estoque.sql"
> "%SETUP%" echo CREATE DATABASE estoque ENCODING 'UTF8';
>> "%SETUP%" echo \c estoque
>> "%SETUP%" echo \i '%D%schema.sql'

echo.
echo Digite a senha do PostgreSQL quando for pedida (ela nao aparece na tela).
echo Se o banco "estoque" ja existir, o script para sem alterar nada.
echo.
"%PSQL%" -U %PGUSER% -d postgres -v ON_ERROR_STOP=1 -f "%SETUP%"

echo.
if errorlevel 1 (
  echo *** ERRO: veja a mensagem acima. Copie e envie ao Claude se precisar de ajuda. ***
) else (
  echo *** Banco "estoque" criado com sucesso! ***
)
del "%SETUP%" >nul 2>&1
pause

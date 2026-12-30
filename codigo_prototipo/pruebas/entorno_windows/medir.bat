@echo off
rem Medicion completa (O1 + O2) con doble clic. Abre Git Bash, cambia a 06_prototipo y ejecuta
rem pruebas/entorno_windows/medir_todo.sh, impidiendo que Windows se suspenda mientras dura.
rem Es reanudable como medir_todo.sh: si se corta, se vuelve a abrir y salta las series completas.
rem Uso: doble clic, o desde cmd: medir.bat [linea-base|modelo|ambas]
rem      (REPETICIONES, CALENTAMIENTO y RESULTADOS se pueden fijar antes con "set").
setlocal
title Medicion O1 + O2 - no cerrar esta ventana

for %%I in ("%~dp0..\..") do set "PROTOTIPO=%%~fI"

rem bash.exe de Git para Windows
set "BASH_GIT="
if exist "%ProgramFiles%\Git\bin\bash.exe" set "BASH_GIT=%ProgramFiles%\Git\bin\bash.exe"
if not defined BASH_GIT if exist "%ProgramW6432%\Git\bin\bash.exe" set "BASH_GIT=%ProgramW6432%\Git\bin\bash.exe"
if not defined BASH_GIT if exist "%LOCALAPPDATA%\Programs\Git\bin\bash.exe" set "BASH_GIT=%LOCALAPPDATA%\Programs\Git\bin\bash.exe"
if not defined BASH_GIT for /f "delims=" %%G in ('where git.exe 2^>nul') do if not defined BASH_GIT if exist "%%~dpG..\bin\bash.exe" set "BASH_GIT=%%~fG\..\..\bin\bash.exe"
if not defined BASH_GIT echo No se encontro Git Bash. Instalelo con: winget install Git.Git
if not defined BASH_GIT pause
if not defined BASH_GIT exit /b 1

echo Prototipo: %PROTOTIPO%
echo Git Bash:  %BASH_GIT%
echo Windows no se suspendera mientras dure la medicion (la pantalla si puede apagarse).
echo.

rem Pedido de no suspension: un PowerShell en segundo plano que dura mientras exista la marca
rem (se borra al terminar) y mientras esta ventana siga abierta.
set "MARCA=%TEMP%\medicion_tesis_%RANDOM%%RANDOM%.marca"
echo %DATE% %TIME%> "%MARCA%"
start "" /b powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0mantener_despierto.ps1" -Marca "%MARCA%"

set "CHERE_INVOKING=1"
"%BASH_GIT%" --login -c "cd \"$(cygpath -u \"$0\")\" && pruebas/entorno_windows/medir_todo.sh \"$@\"" "%PROTOTIPO%" %*
set "SALIDA=%ERRORLEVEL%"
del "%MARCA%" >nul 2>&1

set "DONDE=%PROTOTIPO%\pruebas\resultados"
if defined RESULTADOS set "DONDE=%RESULTADOS%"
echo.
echo ======================================================================
if "%SALIDA%"=="0" echo  Medicion terminada. Resultados y bitacora en:
if not "%SALIDA%"=="0" echo  La medicion se detuvo con errores, codigo %SALIDA%. Revise el mensaje de arriba.
if not "%SALIDA%"=="0" echo  Para reanudar, abra de nuevo medir.bat: salta las series completas. Resultados en:
echo    %DONDE%
echo  Resumen: resumen.csv y fichas.csv en esa carpeta; registro completo en bitacora.txt.
if "%SALIDA%"=="0" echo  Siguiente paso, en Git Bash desde la carpeta del repositorio:
if "%SALIDA%"=="0" echo    git add 06_prototipo/pruebas/resultados
if "%SALIDA%"=="0" echo    git commit -m "Medicion O1 y O2"  y luego  git push
echo  Windows ya puede suspenderse de nuevo.
echo ======================================================================
pause
endlocal & exit /b %SALIDA%

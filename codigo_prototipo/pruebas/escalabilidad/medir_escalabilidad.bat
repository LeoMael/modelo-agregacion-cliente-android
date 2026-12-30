@echo off
rem Prueba de escalabilidad (escenario "escalar") con doble clic, o lanzada por WMI. Abre Git Bash,
rem cambia a 06_prototipo y ejecuta pruebas/escalabilidad/medir_escalabilidad.sh, impidiendo que
rem Windows se suspenda mientras dura (mismo mecanismo que entorno_windows\medir.bat).
rem Es reanudable: si se corta, se vuelve a abrir y salta los niveles completos.
rem Uso: doble clic, o desde cmd: medir_escalabilidad.bat [perfiles en GB, p. ej. 2 3 4 8]
rem      (NIVELES, REPETICIONES, CALENTAMIENTO, CATALOGO y RESULTADOS_ESC se pueden fijar con "set").
setlocal
title Prueba de escalabilidad - no cerrar esta ventana

for %%I in ("%~dp0..\..") do set "PROTOTIPO=%%~fI"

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
echo Windows no se suspendera mientras dure la prueba (la pantalla si puede apagarse).
echo.

set "MARCA=%TEMP%\escalabilidad_tesis_%RANDOM%%RANDOM%.marca"
echo %DATE% %TIME%> "%MARCA%"
start "" /b powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0..\entorno_windows\mantener_despierto.ps1" -Marca "%MARCA%"

set "CHERE_INVOKING=1"
"%BASH_GIT%" --login -c "cd \"$(cygpath -u \"$0\")\" && pruebas/escalabilidad/medir_escalabilidad.sh \"$@\"" "%PROTOTIPO%" %*
set "SALIDA=%ERRORLEVEL%"
del "%MARCA%" >nul 2>&1

set "DONDE=%PROTOTIPO%\pruebas\escalabilidad\resultados"
if defined RESULTADOS_ESC set "DONDE=%RESULTADOS_ESC%"
echo.
echo ======================================================================
if "%SALIDA%"=="0" echo  Prueba de escalabilidad terminada. Resultados y bitacora en:
if not "%SALIDA%"=="0" echo  La prueba se detuvo con errores, codigo %SALIDA%. Revise el mensaje de arriba.
if not "%SALIDA%"=="0" echo  Para reanudar, abra de nuevo medir_escalabilidad.bat. Resultados en:
echo    %DONDE%
echo  Resumen: resumen.csv, saturacion.csv y figuras\ en esa carpeta; registro en bitacora.txt.
echo  Windows ya puede suspenderse de nuevo.
echo ======================================================================
if not defined SIN_PAUSA pause
endlocal & exit /b %SALIDA%

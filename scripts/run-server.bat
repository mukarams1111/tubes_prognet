@echo off
REM ================================================
REM  KantinQueue - Server Launcher (Windows)
REM  Jalankan dari root project:
REM    scripts\run-server.bat [port]
REM ================================================
setlocal

set "ROOT=%~dp0.."
cd /d "%ROOT%"

set "JAR=target\KantinQueue-1.0.jar"
if not exist "%JAR%" (
    echo [ERROR] Fat jar belum dibangun. Jalankan: mvn clean package
    exit /b 1
)

set "PORT=%~1"
if "%PORT%"=="" set "PORT=5555"

echo [*] Menjalankan KantinQueue Server di port %PORT%...
java -cp "%JAR%" kantinqueue.server.KantinServer %PORT%
endlocal
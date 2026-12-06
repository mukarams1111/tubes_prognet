@echo off
REM ================================================
REM  KantinQueue - Client Launcher (Windows)
REM  Menjalankan GUI RoleLauncher.
REM ================================================
setlocal

set "ROOT=%~dp0.."
cd /d "%ROOT%"

set "JAR=target\KantinQueue-1.0.jar"
if not exist "%JAR%" (
    echo [ERROR] Fat jar belum dibangun. Jalankan: mvn clean package
    exit /b 1
)

echo [*] Menjalankan KantinQueue Client...
java -jar "%JAR%"
endlocal
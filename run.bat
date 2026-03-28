@echo off
setlocal

set ROOT=%~dp0
set JAR=%ROOT%bet-server-homeworks.jar

if not exist "%JAR%" (
  echo Jar not found. Please run build.bat first.
  exit /b 1
)

rem Pass optional port as first argument (default is 8001 inside BetServer).
java -jar "%JAR%" %1


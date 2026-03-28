@echo off
setlocal

set ROOT=%~dp0
set SRC=%ROOT%src\main\java
set BIN=%ROOT%bin
set JAR=%ROOT%bet-server-homeworks.jar

if exist "%BIN%" rmdir /s /q "%BIN%"
mkdir "%BIN%"

echo Compiling...
javac -encoding UTF-8 -d "%BIN%" -sourcepath "%SRC%" "%SRC%\betserver\BetServer.java"
if errorlevel 1 exit /b 1

echo Creating jar...
if exist "%JAR%" del /q "%JAR%"
jar cfe "%JAR%" betserver.BetServer -C "%BIN%" .
if errorlevel 1 exit /b 1

echo Build complete: %JAR%


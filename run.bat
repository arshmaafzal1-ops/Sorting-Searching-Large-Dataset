@echo off
rem Compile and run (Windows). Double-click or run from the project root:  run.bat
cd /d "%~dp0"
if not exist bin mkdir bin
javac -d bin src\*.java
if errorlevel 1 pause & exit /b 1
java -Xmx2g -cp bin Main %*
pause

@echo off
chcp 65001 >nul
cd /d "%~dp0"
if not exist SupplyFlow.jar (
  echo SupplyFlow.jar not found. Run build.bat first.
  pause
  exit /b 1
)
java -jar SupplyFlow.jar
if errorlevel 1 (
  echo.
  echo Java 17 or newer is required. Download it from https://adoptium.net
  pause
)

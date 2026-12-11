@echo off
chcp 65001 >nul
cd /d "%~dp0"
java -jar SupplyFlow.jar --server
pause

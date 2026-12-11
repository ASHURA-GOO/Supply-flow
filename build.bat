@echo off
chcp 65001 >nul
cd /d "%~dp0"
if exist build\classes rmdir /s /q build\classes
mkdir build\classes
dir /s /b src\main\java\*.java > build\sources.txt
javac --release 17 -encoding UTF-8 -d build\classes @build\sources.txt || goto :err
xcopy /e /i /y src\main\resources\web build\classes\web >nul
echo Main-Class: com.supplyflow.Main> build\manifest.txt
jar cfm SupplyFlow.jar build\manifest.txt -C build\classes . || goto :err
echo Built SupplyFlow.jar
pause
exit /b 0
:err
echo Build failed. Make sure a JDK 17+ is installed (javac must be on PATH).
pause
exit /b 1

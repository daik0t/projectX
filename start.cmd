@echo off
chcp 65001 >nul

REM --- Проверка/запуск Docker Desktop ---
docker info >nul 2>&1
if %errorlevel% equ 0 (
    echo Docker уже запущен.
    goto :redis
)

echo Запуск Docker Desktop...
start "" "C:\Program Files\Docker\Docker\Docker Desktop.exe"

set /a WAIT=0
:waitdocker
docker info >nul 2>&1
if %errorlevel% equ 0 goto :dockerready
timeout /t 3 /nobreak >nul
set /a WAIT+=3
if %WAIT% lss 120 goto :waitdocker
echo Docker не запустился за 120 сек.
pause
exit /b 1

:dockerready
echo Docker готов.

:redis
echo Запуск Redis...
docker start redis
if errorlevel 1 (
    echo Контейнер redis не найден — создаю...
    docker run -d --name redis -p 6379:6379 redis
)
timeout /t 3 /nobreak >nul

start "Backend" cmd /k "cd /d "%~dp0projectx" && mvnw.cmd spring-boot:run"
start "Frontend" cmd /k "cd /d "%~dp0frontend" && npm run dev"
pause
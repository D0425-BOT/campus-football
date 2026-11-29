@echo off
chcp 65001 >nul
title Verify Full Flow - 40 Steps
cd /d "%~dp0"
if not defined MYSQL_PASSWORD set "MYSQL_PASSWORD=123456"
set "MYSQL=C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"
set "PY=py -3"

echo.
echo  ============================================================
echo    Full-flow verification - 40 steps across 5 roles
echo  ============================================================
echo.
echo  Prerequisite: the system must be RUNNING (backend 8080).
echo  This script will RESET demo data to a clean state first.
echo.
echo  Press any key to continue ...
pause >nul

echo.
echo [1/3] Resetting to clean demo state ...
"%MYSQL%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "db\reset_clear.sql" >nul 2>&1
if errorlevel 1 goto ERR
"%MYSQL%" -uroot -p%MYSQL_PASSWORD% --default-character-set=utf8mb4 < "db\schema.sql" >nul 2>&1
if errorlevel 1 goto ERR
"%MYSQL%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "db\sample_data.sql" >nul 2>&1
if errorlevel 1 goto ERR

echo [2/3] Running 40-step full flow ...
%PY% "db\verify_flow.py"
if errorlevel 1 goto ERR_PY

echo.
echo [3/3] Restoring clean demo state for presentation ...
"%MYSQL%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "db\reset_clear.sql" >nul 2>&1
"%MYSQL%" -uroot -p%MYSQL_PASSWORD% --default-character-set=utf8mb4 < "db\schema.sql" >nul 2>&1
"%MYSQL%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "db\sample_data.sql" >nul 2>&1

echo.
echo  Done. Detailed results saved to: db\flow_results.json
echo.
pause
exit /b 0

:ERR
echo [ERROR] Database reset failed. Check MySQL80 service and root password (123456).
pause
exit /b 1
:ERR_PY
echo [ERROR] Backend not reachable at 127.0.0.1:8080, or Python missing.
echo          Start the system first (yi-jian-qi-dong.bat), then retry.
pause
exit /b 1

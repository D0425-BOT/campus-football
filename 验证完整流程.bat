@echo off
chcp 936 >nul
title Verify Full Flow - 41 Steps
cd /d "%~dp0"
if not defined MYSQL_PASSWORD set "MYSQL_PASSWORD=123456"

rem ---------- auto-detect mysql client and python ----------
call "%~dp0env.bat"
if not defined PY_CMD set "PY_CMD=python"

echo.
echo  ============================================================
echo    Full-flow verification - 41 steps across 5 roles
echo  ============================================================
echo.
echo  Prerequisite: the system must be RUNNING (backend 8080).
echo  This script will RESET demo data to a clean state first.
echo.
echo  Press any key to continue ...
pause >nul

if not defined MYSQL_CMD goto ERR_MYSQL

echo.
echo [1/3] Resetting to clean demo state ...
"%MYSQL_CMD%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "db\reset_clear.sql" >nul 2>&1
if errorlevel 1 goto ERR
"%MYSQL_CMD%" -uroot -p%MYSQL_PASSWORD% --default-character-set=utf8mb4 < "db\schema.sql" >nul 2>&1
if errorlevel 1 goto ERR
"%MYSQL_CMD%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "db\sample_data.sql" >nul 2>&1
if errorlevel 1 goto ERR

echo [2/3] Running 41-step full flow ...
%PY_CMD% "db\verify_flow.py"
if errorlevel 1 goto ERR_PY

echo.
echo [3/3] Restoring clean demo state for presentation ...
"%MYSQL_CMD%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "db\reset_clear.sql" >nul 2>&1
"%MYSQL_CMD%" -uroot -p%MYSQL_PASSWORD% --default-character-set=utf8mb4 < "db\schema.sql" >nul 2>&1
"%MYSQL_CMD%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "db\sample_data.sql" >nul 2>&1

echo.
echo  Done. Detailed results saved to: db\flow_results.json
echo.
pause
exit /b 0

:ERR_MYSQL
echo [ERROR] mysql.exe not found. Install MySQL 8.0 and add its bin to PATH, or set MYSQL_HOME.
pause
exit /b 1
:ERR
echo [ERROR] Database reset failed. Check MySQL80 service and root password (default 123456).
pause
exit /b 1
:ERR_PY
echo [ERROR] Backend not reachable at 127.0.0.1:8080, or Python missing.
echo          Start the system first (double-click 一键启动系统.bat), then retry.
pause
exit /b 1

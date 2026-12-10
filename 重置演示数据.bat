@echo off
chcp 936 >nul
title 重置演示数据
cd /d "%~dp0"
if not defined MYSQL_PASSWORD set "MYSQL_PASSWORD=123456"

rem ---------- auto-detect mysql client ----------
call "%~dp0env.bat"
set "SCHEMA=db\schema.sql"
set "MATRIX=db\migrations\V3__accounts_matrix_reset.sql"

echo.
echo   本操作会把演示数据恢复到刚交付时的初始状态。
echo   你在页面上新增/修改/删除的数据都会被清空并重建。
echo.
if not defined MYSQL_CMD goto ERR_MYSQL
set /p OK=确定继续吗？(输入 Y 回车): 
if /I not "%OK%"=="Y" (echo 已取消。 & "%SystemRoot%\System32\ping.exe" -n 3 127.0.0.1 >nul & exit /b 0)

echo [1/4] 清空业务表 ...
"%MYSQL_CMD%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "db\reset_clear.sql" >nul 2>&1
if errorlevel 1 goto ERR

echo [2/4] 重建表结构与种子数据 ...
if not exist "%SCHEMA%" goto ERR_SCHEMA
"%MYSQL_CMD%" -uroot -p%MYSQL_PASSWORD% --default-character-set=utf8mb4 < "%SCHEMA%" >nul 2>&1
if errorlevel 1 goto ERR

echo [3/4] 重新导入整赛季演示数据 ...
"%MYSQL_CMD%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "db\sample_data.sql" >nul 2>&1
if errorlevel 1 goto ERR

echo [4/4] 补齐账号与角色矩阵（247 账号）...
if not exist "%MATRIX%" goto ERR_MATRIX
"%MYSQL_CMD%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "%MATRIX%" >nul 2>&1
if errorlevel 1 goto ERR

echo.
echo   重置完成！刷新浏览器即可看到初始状态。
echo   注：正在运行的后端无需重启，直接刷新页面即可。
echo.
pause
exit /b 0

:ERR_MYSQL
echo.
echo [错误] 没找到 MySQL 客户端 mysql.exe。
echo        请安装 MySQL 8.0 并把 bin 加入 PATH，或设置环境变量 MYSQL_HOME。
goto FAIL
:ERR_MATRIX
echo [错误] 找不到账号与角色矩阵脚本：%MATRIX%
goto FAIL
:ERR_SCHEMA
echo [错误] 找不到表结构脚本：%SCHEMA%
goto FAIL
:ERR
echo.
echo [错误] 重置失败。
echo        请确认：1) MySQL80 服务在运行
echo              2) root 密码正确（默认 123456，可设 MYSQL_PASSWORD 覆盖）
goto FAIL
:FAIL
echo.
pause
exit /b 1

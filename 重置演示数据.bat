@echo off
chcp 936 >nul
title 重置演示数据
cd /d "%~dp0"
if not defined MYSQL_PASSWORD set "MYSQL_PASSWORD=123456"
set "MYSQL=C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"
set "SCHEMA=db\schema.sql"

echo.
echo   本操作会把演示数据恢复到刚交付时的初始状态。
echo   你在页面上新增/修改/删除的数据都会被清空并重建。
echo.
set /p OK=确定继续吗？(输入 Y 回车): 
if /I not "%OK%"=="Y" (echo 已取消。 & timeout /t 2 /nobreak >nul & exit /b 0)

echo [1/3] 清空业务表 ...
"%MYSQL%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "db\reset_clear.sql" >nul 2>&1
if errorlevel 1 goto ERR

echo [2/3] 重建表结构与种子数据 ...
if not exist "%SCHEMA%" goto ERR_SCHEMA
"%MYSQL%" -uroot -p%MYSQL_PASSWORD% --default-character-set=utf8mb4 < "%SCHEMA%" >nul 2>&1
if errorlevel 1 goto ERR

echo [3/3] 重新导入整赛季演示数据 ...
"%MYSQL%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "db\sample_data.sql" >nul 2>&1
if errorlevel 1 goto ERR

echo.
echo   重置完成！刷新浏览器即可看到初始状态。
echo   注：正在运行的后端无需重启，直接刷新页面即可。
echo.
pause
exit /b 0

:ERR_SCHEMA
echo [错误] 找不到表结构脚本：%SCHEMA%
goto FAIL
:ERR
echo [错误] 重置失败，请确认 MySQL80 服务在运行、root 密码为 123456
goto FAIL
:FAIL
echo 请把上面的提示截图发我。
pause
exit /b 1

@echo off
chcp 936 >nul
title 东大足球联赛管理系统 - 一键启动
setlocal enabledelayedexpansion
cd /d "%~dp0"
if not defined MYSQL_PASSWORD set "MYSQL_PASSWORD=123456"

set "JDK=D:\dev\jdk-17\bin\java.exe"
set "MVN=D:\dev\apache-maven-3.9.16\bin\mvn.cmd"
set "NODEDIR=C:\Users\dongdawei\.workbuddy\binaries\node\versions\22.22.2-6"
set "MYSQL=C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"
set "PATH=%NODEDIR%;%PATH%"
set "JAVA_HOME=D:\dev\jdk-17"
set "BACKEND=%CD%\backend"
set "FRONTEND=%CD%\frontend"
set "JAR=%BACKEND%\target\campus-football.jar"

echo.
echo   ============================================================
echo      东大校园足球俱乐部联赛综合管理系统  -  一键启动
echo   ============================================================
echo.

echo [1/6] 检查环境 ...
if not exist "%JDK%" goto ERR_JDK
if not exist "%MVN%" goto ERR_MVN
if not exist "%NODEDIR%\npm.cmd" goto ERR_NODE
if not exist "%MYSQL%" goto ERR_MYSQL
echo       JDK17 / Maven / Node / MySQL 全部就绪

echo [2/6] 检查数据库 ...
"%MYSQL%" -uroot -p%MYSQL_PASSWORD% -e "USE campus_football;" >nul 2>&1
if errorlevel 1 goto ERR_DB
echo       campus_football 库连接正常

echo [3/6] 导入整赛季演示数据（可重复执行，不会覆盖已有数据）...
"%MYSQL%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "%CD%\db\sample_data.sql" >nul 2>&1
echo       演示数据就绪

echo [4/6] 编译后端（首次需要 1-2 分钟，之后跳过）...
if not exist "%JAR%" (
  pushd "%BACKEND%"
  call "%MVN%" -q -B clean package -DskipTests
  popd
)
if not exist "%JAR%" goto ERR_BUILD
echo       后端 Jar 就绪

echo [5/6] 检查前端依赖 ...
if not exist "%FRONTEND%\node_modules" (
  pushd "%FRONTEND%"
  call "%NODEDIR%\npm.cmd" install --no-audit --no-fund
  popd
)
echo       前端依赖就绪

echo [6/6] 启动服务 ...
start "后端 SpringBoot 8080 - 请勿关闭" /D "%BACKEND%" "%JDK%" -jar "%JAR%" --server.port=8080
start "前端 Vite 5173 - 请勿关闭" /D "%FRONTEND%" "%NODEDIR%\node.exe" "%FRONTEND%\node_modules\vite\bin\vite.js" --host 127.0.0.1 --port 5173

echo       等待后端就绪 ...
set /a TRY=0
:WAIT
set /a TRY+=1
if !TRY! GEQ 90 goto ERR_TIMEOUT
curl -s -o nul --max-time 2 "http://127.0.0.1:8080/api/health" >nul 2>&1
if errorlevel 1 (
  timeout /t 2 /nobreak >nul
  goto WAIT
)

echo.
echo   ============================================================
echo      启动成功！即将自动打开浏览器
echo.
echo      访问地址： http://localhost:5173
echo      演示账号： 20260001 ~ 20260005
echo      统一密码： Football@2026
echo.
echo      出现两个黑色窗口是正常的服务进程，不要关闭。
echo      要停止系统，直接双击「停止系统.bat」或关闭那两个窗口。
echo   ============================================================
echo.
start "" "http://localhost:5173"
timeout /t 3 /nobreak >nul
exit /b 0

:ERR_JDK
echo [错误] 找不到 JDK17：%JDK%
goto FAIL
:ERR_MVN
echo [错误] 找不到 Maven：%MVN%
goto FAIL
:ERR_NODE
echo [错误] 找不到 Node：%NODEDIR%
goto FAIL
:ERR_MYSQL
echo [错误] 找不到 MySQL 客户端：%MYSQL%
goto FAIL
:ERR_DB
echo [错误] 连不上 campus_football 数据库，请确认 MySQL80 服务在运行、root 密码为 123456
goto FAIL
:ERR_BUILD
echo [错误] 后端编译失败，请把「后端」窗口里的红色报错截图发我
goto FAIL
:ERR_TIMEOUT
echo [错误] 后端 90 秒内未就绪，请查看「后端 SpringBoot」窗口的日志
goto FAIL
:FAIL
echo.
echo 启动未完成，请把上面的提示截图发我。
pause
exit /b 1

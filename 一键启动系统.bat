@echo off
chcp 936 >nul
title 东大足球联赛管理系统 - 一键启动
setlocal enabledelayedexpansion
cd /d "%~dp0"
if not defined MYSQL_PASSWORD set "MYSQL_PASSWORD=123456"

rem ---------- auto-detect toolchain ----------
call "%~dp0env.bat"

set "BACKEND=%CD%\backend"
set "FRONTEND=%CD%\frontend"
set "JAR=%BACKEND%\target\campus-football.jar"

echo.
echo   ============================================================
echo      东大校园足球俱乐部联赛综合管理系统  -  一键启动
echo   ============================================================
echo.

echo [1/7] 检查环境 ...
if not defined JAVA_CMD goto ERR_JDK
if not defined MVN_CMD goto ERR_MVN
if not defined NODE_CMD goto ERR_NODE
if not defined MYSQL_CMD goto ERR_MYSQL
echo       JDK   : %JAVA_CMD%
echo       Maven : %MVN_CMD%
echo       Node  : %NODE_CMD%
echo       MySQL : %MYSQL_CMD%
echo       环境就绪。

echo [2/7] 检查数据库 ...
"%MYSQL_CMD%" -uroot -p%MYSQL_PASSWORD% -e "USE campus_football;" >nul 2>&1
if errorlevel 1 goto ERR_DB
echo       campus_football 库连接正常

echo [3/7] 检查并升级数据库结构（幂等，可重复执行）...
if exist "%CD%\db\migrations\V2__account_logout_discipline_transfer.sql" (
  "%MYSQL_CMD%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "%CD%\db\migrations\V2__account_logout_discipline_transfer.sql" >"%TEMP%\cf_v2_migrate.log" 2>&1
  if errorlevel 1 (
    echo       [错误] 数据库结构升级失败，详情见 %TEMP%\cf_v2_migrate.log
    goto ERR_DB
  )
  echo       数据库结构已检查（账号注销 / 违纪转交字段）
)
if exist "%CD%\db\migrations\V3__accounts_matrix_reset.sql" (
  "%MYSQL_CMD%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "%CD%\db\migrations\V3__accounts_matrix_reset.sql" >"%TEMP%\cf_v3_migrate.log" 2>&1
  if errorlevel 1 (
    echo       [错误] 账号矩阵校准失败，详情见 %TEMP%\cf_v3_migrate.log
    goto ERR_DB
  )
  echo       账号矩阵已检查（1 学校 / 11 学院 / 15 裁判 / 20 教练 / 200 学生）
)
if exist "%CD%\db\migrations\V4__dual_college_score_confirm.sql" (
  "%MYSQL_CMD%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "%CD%\db\migrations\V4__dual_college_score_confirm.sql" >"%TEMP%\cf_v4_migrate.log" 2>&1
  if errorlevel 1 (
    echo       [错误] 成绩双学院确认字段升级失败，详情见 %TEMP%\cf_v4_migrate.log
    goto ERR_DB
  )
  echo       成绩确认结构已检查（主队学院 + 客队学院分别确认）
)
if exist "%CD%\db\migrations\V5__event_registration_deadline.sql" (
  "%MYSQL_CMD%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "%CD%\db\migrations\V5__event_registration_deadline.sql" >"%TEMP%\cf_v5_migrate.log" 2>&1
  if errorlevel 1 (
    echo       [错误] 报名截止字段升级失败，详情见 %TEMP%\cf_v5_migrate.log
    goto ERR_DB
  )
  echo       报名结构已检查（赛事报名截止时间）
)
if exist "%CD%\db\migrations\V6__closure_fixes.sql" (
  "%MYSQL_CMD%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "%CD%\db\migrations\V6__closure_fixes.sql" >"%TEMP%\cf_v6_migrate.log" 2>&1
  if errorlevel 1 (
    echo       [错误] 违纪结案字段升级失败，详情见 %TEMP%\cf_v6_migrate.log
    goto ERR_DB
  )
  echo       业务闭环结构已检查（违纪案件结案字段）
)
if exist "%CD%\db\migrations\V7__event_publish.sql" (
  "%MYSQL_CMD%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "%CD%\db\migrations\V7__event_publish.sql" >"%TEMP%\cf_v7_migrate.log" 2>&1
  if errorlevel 1 (
    echo       [错误] 赛事发布字段升级失败，详情见 %TEMP%\cf_v7_migrate.log
    goto ERR_DB
  )
  echo       赛事发布结构已检查（草稿/已发布）
)
if exist "%CD%\db\migrations\V8__coach_registration_menu.sql" (
  "%MYSQL_CMD%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "%CD%\db\migrations\V8__coach_registration_menu.sql" >"%TEMP%\cf_v8_migrate.log" 2>&1
  if errorlevel 1 (
    echo       [错误] 报名菜单移交失败，详情见 %TEMP%\cf_v8_migrate.log
    goto ERR_DB
  )
  echo       报名菜单已检查（主教练代报名）
)
if exist "%CD%\db\migrations\V9__two_stage_event_publish.sql" (
  "%MYSQL_CMD%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "%CD%\db\migrations\V9__two_stage_event_publish.sql" >"%TEMP%\cf_v9_migrate.log" 2>&1
  if errorlevel 1 (
    echo       [错误] 两级赛事发布迁移失败，详情见 %TEMP%\cf_v9_migrate.log
    goto ERR_DB
  )
  echo       两级赛事发布已检查（学校→学院→主教练）
)
if exist "%CD%\db\migrations\V10__event_flow_scope_and_cleanup.sql" (
  "%MYSQL_CMD%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "%CD%\db\migrations\V10__event_flow_scope_and_cleanup.sql" >"%TEMP%\cf_v10_migrate.log" 2>&1
  if errorlevel 1 (
    echo       [错误] 本队隔离与赛事删除联动迁移失败，详情见 %TEMP%\cf_v10_migrate.log
    goto ERR_DB
  )
  echo       本队隔离与赛事删除联动已检查
)
if exist "%CD%\db\migrations\V11__message_backfill_fix.sql" (
  "%MYSQL_CMD%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "%CD%\db\migrations\V11__message_backfill_fix.sql" >"%TEMP%\cf_v11_migrate.log" 2>&1
  if errorlevel 1 (
    echo       [错误] 赛事通知回填修复迁移失败，详情见 %TEMP%\cf_v11_migrate.log
    goto ERR_DB
  )
  echo       赛事通知回填修复已检查
)
if exist "%CD%\db\migrations\V12__referee_count_by_event_type.sql" (
  "%MYSQL_CMD%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "%CD%\db\migrations\V12__referee_count_by_event_type.sql" >"%TEMP%\cf_v12_migrate.log" 2>&1
  if errorlevel 1 (
    echo       [错误] 裁判人数规则迁移失败，详情见 %TEMP%\cf_v12_migrate.log
    goto ERR_DB
  )
  echo       按赛制派裁判人数规则已检查
)
if exist "%CD%\db\migrations\V13__coach002_scope_fix.sql" (
  "%MYSQL_CMD%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "%CD%\db\migrations\V13__coach002_scope_fix.sql" >"%TEMP%\cf_v13_migrate.log" 2>&1
  if errorlevel 1 (
    echo       [错误] 教练账号绑定修复迁移失败，详情见 %TEMP%\cf_v13_migrate.log
    goto ERR_DB
  )
  echo       教练账号绑定已检查
)

echo [4/7] 导入整赛季演示数据（可重复执行，不会覆盖已有数据）...
"%MYSQL_CMD%" -uroot -p%MYSQL_PASSWORD% campus_football --default-character-set=utf8mb4 < "%CD%\db\sample_data.sql" >nul 2>&1
echo       演示数据就绪

echo [5/7] 编译后端（clean package，首次 1-2 分钟，之后约 10 秒）...
echo       提示：若上次启动的后端窗口没关，会锁住 Jar 导致打包失败，请先双击「停止系统.bat」。
pushd "%BACKEND%"
call "%MVN_CMD%" -q -B clean package -DskipTests
popd
if errorlevel 1 goto ERR_BUILD
if not exist "%JAR%" goto ERR_BUILD
for %%F in ("%JAR%") do if %%~zF LSS 1000000 goto ERR_BADJAR
echo       后端 Jar 就绪

echo [6/7] 检查前端依赖 ...
if not exist "%FRONTEND%\node_modules" (
  pushd "%FRONTEND%"
  call "%NPM_CMD%" install --no-audit --no-fund
  popd
)
echo       前端依赖就绪

echo [7/7] 启动服务 ...
start "后端 SpringBoot 8080 - 请勿关闭" /D "%BACKEND%" "%JAVA_CMD%" -jar "%JAR%" --server.port=8080
start "前端 Vite 5173 - 请勿关闭" /D "%FRONTEND%" "%NODE_CMD%" "%FRONTEND%\node_modules\vite\bin\vite.js" --host 127.0.0.1 --port 5173

echo       等待后端就绪 ...
set /a TRY=0
:WAIT
set /a TRY+=1
if !TRY! GEQ 90 goto ERR_TIMEOUT
"%SystemRoot%\System32\curl.exe" -s -o nul --max-time 2 "http://127.0.0.1:8080/api/health" >nul 2>&1
if errorlevel 1 (
  "%SystemRoot%\System32\ping.exe" -n 3 127.0.0.1 >nul
  goto WAIT
)

echo.
echo   ============================================================
echo      启动成功！即将自动打开浏览器
echo.
echo      访问地址： http://localhost:5173
echo      学校管理员： SCH001      总学院管理员： COL000
echo      本院管理员： COL001-COL010   裁判： REF001 / REF002-REF015
echo      教练： COA001-COA020      学生球员： STU001 / STU002-STU200
echo      统一密码： Football@2026
echo.
echo      出现两个黑色窗口是正常的服务进程，不要关闭。
echo      要停止系统，直接双击「停止系统.bat」或关闭那两个窗口。
echo   ============================================================
echo.
start "" "http://localhost:5173"
"%SystemRoot%\System32\ping.exe" -n 4 127.0.0.1 >nul
exit /b 0

:ERR_JDK
echo.
echo [错误] 没找到 JDK 17。
echo        请安装 JDK 17 并把 bin 加入 PATH，或设置环境变量 JAVA_HOME。
echo        下载 https://adoptium.net/temurin/releases/?version=17
goto FAIL
:ERR_MVN
echo.
echo [错误] 没找到 Maven。
echo        请安装 Maven 3.9 并把 bin 加入 PATH，或设置环境变量 MAVEN_HOME。
echo        下载 https://maven.apache.org/download.cgi
goto FAIL
:ERR_NODE
echo.
echo [错误] 没找到 Node.js。
echo        请安装 Node.js 18 或更高版本（自带 npm），安装时勾选 Add to PATH。
echo        下载 https://nodejs.org/
goto FAIL
:ERR_MYSQL
echo.
echo [错误] 没找到 MySQL 客户端 mysql.exe。
echo        请安装 MySQL 8.0 并把 bin 加入 PATH，或设置环境变量 MYSQL_HOME。
echo        下载 https://dev.mysql.com/downloads/installer/
goto FAIL
:ERR_DB
echo.
echo [错误] 连不上 campus_football 数据库。
echo        请确认：1) MySQL80 服务已启动
echo              2) root 密码正确（默认 123456，可用环境变量 MYSQL_PASSWORD 覆盖）
echo              3) 已执行建库脚本 db\schema.sql
goto FAIL
:ERR_BUILD
echo.
echo [错误] 后端打包失败。最常见原因：上次启动的后端窗口还开着、锁住了 Jar 文件。
echo        处理：1) 双击「停止系统.bat」或关掉「后端 SpringBoot」黑窗口；
echo              2) 在 backend 目录手动执行：mvn clean package -DskipTests
echo              3) 成功后重新双击本脚本。其它报错请看上方 Maven 红色输出。
goto FAIL
:ERR_BADJAR
echo.
echo [错误] 后端 Jar 不完整（%JAR% 小于 1MB，缺少主清单属性）。
echo        请在 backend 目录手动执行：mvn clean package -DskipTests
echo        执行完再双击本脚本。
goto FAIL
:ERR_TIMEOUT
echo.
echo [错误] 后端 90 秒内未就绪，请查看「后端 SpringBoot」窗口的日志。
goto FAIL
:FAIL
echo.
echo 启动未完成，请按上面的提示处理后重试。
pause
exit /b 1

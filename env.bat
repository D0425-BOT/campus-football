@echo off
chcp 936 >nul
rem ============================================================
rem  Locate JDK / Maven / Node / MySQL / Python automatically.
rem  Called by the .bat launchers. No hard-coded user path.
rem ============================================================

rem ---------- Java ----------
set "JAVA_CMD="
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_CMD=%JAVA_HOME%\bin\java.exe"
if not defined JAVA_CMD for /f "delims=" %%i in ('where java 2^>nul') do if not defined JAVA_CMD set "JAVA_CMD=%%i"
if not defined JAVA_CMD for /d %%d in ("%ProgramFiles%\Java\jdk-17*") do if not defined JAVA_CMD if exist "%%d\bin\java.exe" set "JAVA_CMD=%%d\bin\java.exe"
if not defined JAVA_CMD if exist "%ProgramFiles%\Eclipse Adoptium" for /d %%d in ("%ProgramFiles%\Eclipse Adoptium\jdk-17*") do if not defined JAVA_CMD if exist "%%d\bin\java.exe" set "JAVA_CMD=%%d\bin\java.exe"

if not defined JAVA_HOME if defined JAVA_CMD for %%i in ("%JAVA_CMD%") do set "JAVA_BIN=%%~dpi"
if not defined JAVA_HOME if defined JAVA_BIN set "JAVA_HOME=%JAVA_BIN%.."

rem ---------- Maven ----------
set "MVN_CMD="
if defined MAVEN_HOME if exist "%MAVEN_HOME%\bin\mvn.cmd" set "MVN_CMD=%MAVEN_HOME%\bin\mvn.cmd"
if defined M2_HOME if not defined MVN_CMD if exist "%M2_HOME%\bin\mvn.cmd" set "MVN_CMD=%M2_HOME%\bin\mvn.cmd"
if not defined MVN_CMD for /f "delims=" %%i in ('where mvn 2^>nul') do if not defined MVN_CMD set "MVN_CMD=%%i"

rem ---------- MySQL client ----------
set "MYSQL_CMD="
if defined MYSQL_HOME if exist "%MYSQL_HOME%\bin\mysql.exe" set "MYSQL_CMD=%MYSQL_HOME%\bin\mysql.exe"
if not defined MYSQL_CMD for /f "delims=" %%i in ('where mysql 2^>nul') do if not defined MYSQL_CMD set "MYSQL_CMD=%%i"
if not defined MYSQL_CMD for /d %%d in ("%ProgramFiles%\MySQL\MySQL Server *") do if not defined MYSQL_CMD if exist "%%d\bin\mysql.exe" set "MYSQL_CMD=%%d\bin\mysql.exe"

rem ---------- Node / npm ----------
set "NODE_CMD="
if defined NODE_HOME if exist "%NODE_HOME%\node.exe" set "NODE_CMD=%NODE_HOME%\node.exe"
if not defined NODE_CMD for /f "delims=" %%i in ('where node 2^>nul') do if not defined NODE_CMD set "NODE_CMD=%%i"
if not defined NODE_CMD if exist "%ProgramFiles%\nodejs\node.exe" set "NODE_CMD=%ProgramFiles%\nodejs\node.exe"
if not defined NODE_CMD for /d %%d in ("%USERPROFILE%\.workbuddy\binaries\node\versions\*") do if not defined NODE_CMD if exist "%%d\node.exe" set "NODE_CMD=%%d\node.exe"

set "NPM_CMD="
if defined NODE_CMD for %%i in ("%NODE_CMD%") do set "NODE_DIR=%%~dpi"
if defined NODE_DIR if exist "%NODE_DIR%npm.cmd" set "NPM_CMD=%NODE_DIR%npm.cmd"

rem ---------- Python (verify script only) ----------
set "PY_CMD="
for /f "delims=" %%i in ('where py 2^>nul') do if not defined PY_CMD set "PY_CMD=py -3"
if not defined PY_CMD for /f "delims=" %%i in ('where python 2^>nul') do if not defined PY_CMD set "PY_CMD=python"

exit /b 0

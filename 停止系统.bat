@echo off
chcp 936 >nul
title 停止系统
echo 正在停止占用 8080 / 5173 端口的服务 ...
for /f "tokens=5" %%a in ('netstat -ano ^| findstr ":8080" ^| findstr "LISTENING"') do taskkill /PID %%a /F >nul 2>&1
for /f "tokens=5" %%a in ('netstat -ano ^| findstr ":5173" ^| findstr "LISTENING"') do taskkill /PID %%a /F >nul 2>&1
echo 已停止。
timeout /t 2 /nobreak >nul

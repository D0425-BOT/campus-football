东大校园足球俱乐部联赛综合管理系统 · 交付包
================================================

最快启动（Windows，全程约 3 分钟）：

1. 安装 JDK 17+、Maven 3.9+、Node.js 18+、MySQL 8.0+，装完重新打开 cmd，
   确认这四条都有版本号输出：
       java -version / mvn -v / node -v / mysql --version

2. 启动 MySQL 服务。如果 root 密码不是 123456，先执行（然后重开 cmd）：
       setx MYSQL_PASSWORD 你的密码

3. 在本文件夹打开 cmd，执行一次建库（只需做一次）：
       mysql -uroot -p --default-character-set=utf8mb4 < db\schema.sql

4. 双击「一键启动系统.bat」，等两个黑色窗口都启动完成（首次要下载依赖，约 1-3 分钟）。

5. 浏览器打开 http://localhost:5173 ，用 20260001 / Football@2026 登录。

完整说明请阅读同目录下的「打包与运行说明.md」：
版本要求 / 文件清单 / 逐层验证方法 / 12 项常见问题 / macOS Linux 启动命令。

注意：不要运行「重置演示数据.bat」「验证完整流程.bat」，它们会清空数据库。
停止系统请双击「停止系统.bat」。

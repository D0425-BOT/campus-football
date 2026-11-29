# 数据库说明

## 文件

| 文件 | 作用 |
|---|---|
| `schema.sql` | 建表脚本：D1—D40 共 40 表、6 视图、7 CHECK、90 外键；**幂等**（`IF NOT EXISTS` / `OR REPLACE` / `INSERT IGNORE`），开头没有 `DROP DATABASE` |
| `sample_data.sql` | 整赛季演示数据，幂等（`INSERT IGNORE`），可重复执行，不会覆盖已有数据 |
| `reset_clear.sql` | 清空业务数据（保留账号等基础数据），用于重置演示场景 |
| `verify_flow.py` | 端到端流程验证，41 步 |
| `verify_p0p2.py` | 业务规则回归验证，40 项 |

> 建表脚本已随项目一起放在本目录。克隆后不需要去项目外找 `schema.sql`。

## 导入方式（其它机器也能用）

```bash
# 1. 建库（MySQL 8.0，注意排序规则）
mysql -uroot -p -e "CREATE DATABASE IF NOT EXISTS campus_football DEFAULT CHARSET utf8mb4 COLLATE utf8mb4_0900_ai_ci"

# 2. 建表 + 种子数据
mysql -uroot -p campus_football --default-character-set=utf8mb4 < db/schema.sql

# 3. 演示数据
mysql -uroot -p campus_football --default-character-set=utf8mb4 < db/sample_data.sql
```

Windows 下如果 MySQL 密码不是 `123456`，设环境变量 `MYSQL_PASSWORD` 再双击
`一键启动系统.bat` / `重置演示数据.bat` / `验证完整流程.bat`，脚本会读取该变量，
不会写死本机密码。

**重置演示数据必须按三步走**，少中间一步会导致外键失败被 `INSERT IGNORE` 静默吞掉
（只剩 203 个账号、表全空，却不报任何错）：

```
reset_clear.sql  →  schema.sql  →  sample_data.sql
```

## 数据概览（导入后应一致）

10 个学院、10 支队伍、208 个账号（含 5 个五端测试账号）、8 条资格申请、
119 条名单、10 场赛程、10 条六态成绩、10 条裁判指派、1 条申诉、3 条通知。

演示数据特意保留了两个「违规场景」：
- 第 10 队名单只有 10 人（不足 11 人），用于演示名单报送被拦下；
- 球员 1001 在赛事 1 累计 2 张黄牌触发停赛，在赛事 2 只有 1 张，用于演示**不跨赛事累计**。

## 可移植性：哪些能用，哪些要注意

**可以直接带到别的机器用**：
- 表结构、外键、视图、CHECK 约束、种子数据（赛季 / 规则 / 学院 / 账号）；
- BCrypt 密码哈希，五端测试账号 `20260001`–`20260005` 密码统一 `Football@2026`；
- 公示期、待办截止时间用 `NOW()` / `DATE_ADD(NOW(), ...)` **相对当前时间**生成，
  所以任何时候导入，「公示期内申诉」都能正常演示。

**有几点限制，提前知道免得踩坑**：

1. **比赛日期写死在 2026 年 3 月**。界面上看到的是历史赛季，不影响功能；
   但「判罚申诉」从**比赛结束时间**起算 48 小时，因此用 `appeal_type=1` 提交判罚申诉会判超时。
   要演示"48 小时内申诉成功"，请用**成绩申诉**（从公示结束时间起算，公示结束时间是相对当前时间算的）。
2. **附件只有数据库记录，没有真实文件**。`d27_attachment` 里的 `/upload/record_1.pdf` 等是示意路径，
   仓库里没有对应 PDF/JPG，点下载会 404。这是演示数据，不提供真实附件文件。
3. **依赖 MySQL 8.0**。排序规则 `utf8mb4_0900_ai_ci` 是 8.0 才有的，MySQL 5.7 会建库失败。
4. **只在本机演示用**。正式部署前改掉所有演示账号密码，关闭
   `application.yml` 里的 `app.init.sample-data`，不要把这些账号暴露到公网。

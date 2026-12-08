# -*- coding: utf-8 -*-
"""把仓库里写死的旧账号替换为统一编号（一次性脚本，执行完可保留作审计）。

映射与 db/migrations/V3__accounts_matrix_reset.sql 的 6.5 段完全一致：
SCH001 / COL000 / COL001-010 / REF001-015 / COA001-020 / STU001-200
"""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent.parent

m = {
    "20260001": "SCH001",
    "20260002": "COL000",
    "20260003": "REF001",
    "20260004": "COA001",
    "20260005": "STU001",
}
# 本院管理员：20260011..20260019 -> COL002..COL010，20260020 -> COL001
for c in range(2, 11):
    m[f"2026{9 + c:04d}"] = f"COL{c:03d}"
m["20260020"] = "COL001"
# 裁判：REF20260001..14 -> REF002..REF015
for n in range(1, 15):
    m[f"REF2026{n:04d}"] = f"REF{n+1:03d}"
# 教练：COA01B -> COA002，COA02A -> COA003 ... COA10B -> COA020
m["COA01B"] = "COA002"
for c in range(2, 11):
    m[f"COA{c:02d}A"] = f"COA{2*c-1:03d}"
    m[f"COA{c:02d}B"] = f"COA{2*c:03d}"
# 学生：20260005 已映射 STU001；STU1001-1019 -> STU002-020；STU1021-1200 -> STU021-200
for n in range(1001, 1020):
    m[f"STU{n}"] = f"STU{n-999:03d}"
for n in range(1021, 1201):
    m[f"STU{n}"] = f"STU{n-1000:03d}"

# 长键优先，避免 REF20260001 被 20260001 先替换成 REF SCH001
keys = sorted(m, key=len, reverse=True)

FILES = [
    "db/verify_p0p2.py", "db/verify_flow.py", "db/e2e_event_flow.py",
    "db/schema.sql", "db/sample_data.sql", "db/README.md",
    "db/_src/gen_schema.py",
    "frontend/src/views/Login.vue", "frontend/src/views/Landing.vue",
    "README.md", "一键启动系统.bat", "打包与运行说明.md",
    "赛事全生命周期流程说明.md", "赛事端到端实战操作手册.md",
]

for rel in FILES:
    p = ROOT / rel
    if not p.exists():
        print(f"skip (missing): {rel}")
        continue
    raw = p.read_bytes()
    try:
        s = raw.decode("utf-8")
        enc = "utf-8"
    except UnicodeDecodeError:
        s = raw.decode("gbk")
        enc = "gbk"
    orig = s
    for k in keys:
        s = s.replace(k, m[k])
    # STU1020 已删除，样例数据里那一行必须去掉，否则重置时会插回多余账号
    if rel == "db/sample_data.sql":
        s = "\n".join(line for line in s.splitlines() if "STU1020" not in line) + "\n"
    if s != orig:
        p.write_bytes(s.encode(enc))
        print(f"updated: {rel}")
    else:
        print(f"unchanged: {rel}")

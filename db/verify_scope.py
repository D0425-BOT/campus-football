# -*- coding: utf-8 -*-
"""三类行级隔离修复的端到端验证（临时库 campus_football_scope / 8081）。"""
import json, subprocess, urllib.request, urllib.error

BASE = "http://127.0.0.1:8081/api"
PWD = "Football@2026"
MYSQL = r"C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"
DB = "campus_football_scope"
ok = fail = 0


def call(method, path, token=None, body=None):
    data = None
    headers = {}
    if token:
        headers["Authorization"] = "Bearer " + token
    if body is not None:
        data = json.dumps(body).encode()
        headers["Content-Type"] = "application/json"
    req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=20) as r:
            txt = r.read().decode()
            return r.status, json.loads(txt) if txt.strip()[:1] in ("{", "[") else txt
    except urllib.error.HTTPError as e:
        txt = e.read().decode()
        try: return e.code, json.loads(txt)
        except Exception: return e.code, txt
    except Exception as e:
        return 0, str(e)


def data(r): return r.get("data") if isinstance(r, dict) else None
def is_ok(r): return isinstance(r, dict) and r.get("code") == 200
def msg(r): return (r.get("msg") if isinstance(r, dict) else str(r)) or ""


def check(no, name, cond, detail=""):
    global ok, fail
    if cond: ok += 1
    else: fail += 1
    print("%2s. [%s] %s  %s" % (no, "PASS" if cond else "FAIL", name, detail))


def login(acc):
    st, r = call("POST", "/auth/login", body={"accountNo": acc, "password": PWD})
    return (data(r).get("token"), data(r)) if is_ok(r) else (None, {})


def mysql(sql):
    p = subprocess.run([MYSQL, "-uroot", "-p123456", "--default-character-set=utf8mb4",
                        "--database=" + DB, "-e", sql], capture_output=True, timeout=25)
    return p.stdout.decode("utf-8", "ignore")


print("=" * 78)
print("三类行级隔离验证（临时库 %s / 8081）" % DB)
print("=" * 78)

stu = login("STU001")[0]
col2 = login("COL002")[0]
sch = login("SCH001")[0]
assert stu and col2 and sch, "登录失败，请检查后端是否已起"
print("登录：STU001 / COL002 / SCH001 均成功\n")

# ---------- 问题1：学生打卡按本人隔离 ----------
st, r = call("GET", "/data/d29_checkin?page=1&size=200", stu)
rows = data(r).get("rows", []) if is_ok(r) else []
check(1, "学生通用读打卡只见本人(2条)", is_ok(r) and len(rows) == 2
      and all(str(x.get("user_id")) == "5" for x in rows), "共%d条" % len(rows))

st, r = call("GET", "/data/d29_checkin/1", stu)   # user_id=1001 他人打卡
check(2, "学生读他人打卡被拦", not is_ok(r) and "越权" in msg(r), "code=%s %s" % (r.get("code"), msg(r)[:40]))

st, r = call("GET", "/data/d29_checkin/1/references", stu)
check(3, "学生体检他人打卡被拦", not is_ok(r) and "越权" in msg(r), "code=%s %s" % (r.get("code"), msg(r)[:40]))

st, r = call("PUT", "/data/d29_checkin/1", stu, {"checkin_status": 0})
check(4, "学生改他人打卡被拦", not is_ok(r) and "越权" in msg(r), "code=%s %s" % (r.get("code"), msg(r)[:40]))

st, r = call("DELETE", "/data/d29_checkin/1", stu)
check(5, "学生删他人打卡被拦", not is_ok(r) and "越权" in msg(r), "code=%s %s" % (r.get("code"), msg(r)[:40]))

mysql("DELETE FROM d29_checkin WHERE user_id=5 AND plan_id=2;")
st, r = call("POST", "/data/d29_checkin", stu,
             {"plan_id": 2, "user_id": 1001, "checkin_status": 0, "checkin_time": "2026-12-08 10:00:00"})
created = is_ok(r)
uid = str(data(r).get("user_id")) if created else "?"
check(6, "学生新增打卡被强制写成本人", created and uid == "5", "user_id=%s" % uid)

# ---------- 问题2：请假隔离 + applyLeave 业务校验 ----------
st, r = call("GET", "/data/d30_leave?page=1&size=200", stu)
rows = data(r).get("rows", []) if is_ok(r) else []
check(7, "学生通用读请假单只见本人(1条)", is_ok(r) and len(rows) == 1
      and all(str(x.get("user_id")) == "5" for x in rows), "共%d条" % len(rows))

st, r = call("GET", "/data/d30_leave/1", stu)   # user_id=1004 他人请假
check(8, "学生读他人请假单被拦", not is_ok(r) and "越权" in msg(r), "code=%s %s" % (r.get("code"), msg(r)[:40]))

st, r = call("POST", "/m09/leave/apply", stu,
             {"plan_id": 3, "leave_type": 1, "reason": "病假休息一天"})
check(9, "学生对别队未发布计划请假被拦", not is_ok(r) and ("不属于你所在队伍" in msg(r) or "尚未下发" in msg(r)),
      "code=%s %s" % (r.get("code"), msg(r)[:50]))

st, r = call("POST", "/m09/leave/apply", stu,
             {"plan_id": 1, "leave_type": 2, "reason": "家中有事需请假"})
created = is_ok(r)
uid = str(data(r).get("user_id")) if created else "?"
check(10, "学生对本队已发布计划请假成功且写本人", created and uid == "5", "user_id=%s" % uid)

# ---------- 问题3：学院端队伍按本院隔离 ----------
st, r = call("GET", "/data/d05_team?page=1&size=200", col2)
rows = data(r).get("rows", []) if is_ok(r) else []
check(11, "学院端通用读队伍只见本院(1条)", is_ok(r) and len(rows) == 1
      and all(str(x.get("college_id")) == "2" for x in rows), "共%d条" % len(rows))

st, r = call("GET", "/data/d05_team?page=1&size=200", sch)
rows = data(r).get("rows", []) if is_ok(r) else []
check(12, "学校端仍能看全部队伍(11条)", is_ok(r) and len(rows) == 11, "共%d条" % len(rows))

# 找一条别院队伍 id 做越权改删
other = mysql("SELECT id FROM d05_team WHERE college_id<>2 LIMIT 1;").strip().splitlines()
oid = other[1].strip() if other and len(other) > 1 else ""
if oid:
    st, r = call("PUT", "/data/d05_team/" + oid, col2, {"team_name": "越权改名"})
    check(13, "学院端改别院队伍被拦", not is_ok(r) and "越权" in msg(r), "code=%s %s" % (r.get("code"), msg(r)[:40]))
    st, r = call("DELETE", "/data/d05_team/" + oid, col2)
    check(14, "学院端删别院队伍被拦", not is_ok(r) and "越权" in msg(r), "code=%s %s" % (r.get("code"), msg(r)[:40]))
else:
    check(13, "学院端改别院队伍被拦", False, "找不到别院队伍")
    check(14, "学院端删别院队伍被拦", False, "找不到别院队伍")

st, r = call("POST", "/data/d05_team", col2,
             {"team_no": "T-SCOPE", "team_name": "越权建队", "college_id": 1})
created = is_ok(r)
cid = str(data(r).get("college_id")) if created else "?"
check(15, "学院端新增队伍强制写本院", created and cid == "2", "college_id=%s" % cid)

print("\n" + "=" * 78)
print("结果：PASS=%d  FAIL=%d" % (ok, fail))
print("=" * 78)

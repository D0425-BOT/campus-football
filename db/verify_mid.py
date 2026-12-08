# -*- coding: utf-8 -*-
"""中轻微 5 项修复的端到端验证（连临时库 campus_football_mid 的 8081 后端）。
用法：python db/verify_mid.py   （需 8081 临时后端已起，且连的是 campus_football_mid）"""
import json, subprocess, urllib.request, urllib.error

BASE = "http://127.0.0.1:8081/api"
PWD = "Football@2026"
MYSQL = r"C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"
DB = "campus_football_mid"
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


print("=" * 80)
print("中轻微 5 项修复验证（临时库 %s / 8081）" % DB)
print("=" * 80)

stu_token, stu = login("STU001")
sch_token, sch = login("SCH001")
print("登录: 学生=%s 学校=%s\n" % (bool(stu_token), bool(sch_token)))

# ---- 修复1：学生读全部待办/消息被拦 ----
st, r = call("GET", "/data/d38_todo?page=1&size=200", stu_token)
check(1, "学生通用读全部待办被拦(code400)", r.get("code") == 400 and "越权" in msg(r), "code=%s %s" % (r.get("code"), msg(r)[:40]))
st, r = call("GET", "/data/d37_message?page=1&size=200", stu_token)
check(2, "学生通用读全部消息被拦(code400)", r.get("code") == 400 and "越权" in msg(r), "code=%s %s" % (r.get("code"), msg(r)[:40]))
st, r = call("GET", "/query/todos", stu_token)
check(3, "学生仍可经待办首页读本人待办(200)", is_ok(r), "code=%s count=%s" % (st, len(data(r) or [])))
st, r = call("GET", "/messages", stu_token)
check(4, "学生仍可经消息中心读本人消息(200)", is_ok(r), "code=%s count=%s" % (st, len(data(r) or [])))
st, r = call("GET", "/data/d38_todo?page=1&size=5", sch_token)
check(5, "学校端仍可通用读待办(200)", is_ok(r), "code=%s" % st)

# ---- 修复2：令牌随注销/角色变更失效 ----
# 2a 改角色后旧令牌失效（挑一个不用的学生账号 STU200）
t200, _ = login("STU200")
st, r = call("GET", "/query/todos", t200)
before = is_ok(r)
call("POST", "/m01/account/grant-role", sch_token, {"accountNo": "STU200", "roleCode": "REFEREE"})
st, r = call("GET", "/query/todos", t200)
check(6, "改角色后旧令牌失效(code401)", before and r.get("code") == 401, "after code=%s %s" % (r.get("code"), msg(r)[:40]))
# 复原 STU200 为学生，清掉影响
call("POST", "/m01/account/grant-role", sch_token, {"accountNo": "STU200", "roleCode": "STUDENT"})

# 2b 注销后旧令牌失效
t199, _ = login("STU199")
st, r0 = call("GET", "/query/todos", t199)
call("POST", "/m01/account/logout", sch_token, {"accountNo": "STU199", "reason": "验证注销令牌失效"})
st, r = call("GET", "/query/todos", t199)
check(7, "注销后旧令牌失效(code401)", is_ok(r0) and r.get("code") == 401, "after code=%s %s" % (r.get("code"), msg(r)[:40]))
mysql("UPDATE d01_account SET account_status=1, logout_time=NULL, logout_reason=NULL WHERE account_no='STU199';")

# ---- 修复4：不存在的表返回 400 友好提示 ----
st, r = call("GET", "/data/d99_fake", sch_token)
check(8, "不存在的表返回400友好提示", r.get("code") == 400 and "不允许访问的表" in msg(r), "code=%s %s" % (r.get("code"), msg(r)[:50]))

# ---- 修复5：公示期按本人 publish_time 精确取，不被同赛季其它公示带偏 ----
# 成绩3 公示截止 2026-12-09 20:33:45（未到期），此时归档应被拦。
# 构造：把成绩3的 publish_time 临时清空 → 走回退取赛季最新(公示21)，仍能正确拦；再把公示21结束时间改到过去，
#       并插入一条「同赛季更晚公示且未到期」的干扰记录 —— 旧逻辑取最新会被干扰放行，新逻辑精确匹配成绩3自己的公示(已过期)应放行。
# 用更直接的对照：成绩3 有自己的公示21(未到期)。插一条同赛季 id 更大的公示(已过期)。
#   旧逻辑 latestPublicity 取新公示(已过期) → 归档会放行；
#   新逻辑精确取公示21(未到期) → 归档应被拦。
mysql("INSERT INTO d22_publicity (publish_no,season_id,publish_scope,publish_time,publicity_start_time,publicity_end_time,appeal_deadline_time,pause_flag,appeal_count) "
      "VALUES ('P_TEST_FAKE',1,'全校','2026-12-08 07:00:00','2026-12-08 07:00:00','2020-01-01 00:00:00','2020-01-03 00:00:00',0,0);")
# 先确认成绩3 publish_time 与公示21一致
row = mysql("SELECT publish_time FROM d21_score WHERE id=3;").strip().splitlines()[-1]
check(9, "成绩3的publish_time可用于精确关联", "2026-12-07 20:33:45" in row, row)
st, r = call("POST", "/m06/transition", sch_token, {"score_id": 3, "next": "已归档"})
blocked = (not is_ok(r)) and "公示期" in msg(r)
check(10, "归档按本人公示期拦截(不受更晚公示干扰)", blocked, "code=%s %s" % (r.get("code"), msg(r)[:60]))
mysql("DELETE FROM d22_publicity WHERE publish_no='P_TEST_FAKE';")

print("\n" + "=" * 80)
print("结果: %d PASS / %d FAIL" % (ok, fail))
print("=" * 80)

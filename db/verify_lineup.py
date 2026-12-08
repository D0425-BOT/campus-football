# -*- coding: utf-8 -*-
"""
教练阵容跨队污染修复验证（需在临时库 + 8081 临时后端运行）
覆盖：
  1. 提交时只算本队 11 人，不被对方草稿污染（修复前会因对方球员报「不在本队名单」）
  2. 提交只锁定本队阵容，不篡改对方草稿状态
  3. 撤回只撤回本队，不误撤对方已提交阵容
  4. 非参赛方比赛被拦下
可重复运行：开头/结尾都会清理 match 5、6 的阵容数据。
用法：python db/verify_lineup.py
"""
import json, subprocess, urllib.request, urllib.error

BASE = "http://127.0.0.1:8081/api"
PWD = "Football@2026"
MYSQL = r"C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"
DB = "campus_football_fix"
ok = fail = 0


def call(method, path, token=None, body=None):
    data, headers = None, {}
    if token:
        headers["Authorization"] = "Bearer " + token
    if body is not None:
        data = json.dumps(body).encode()
        headers["Content-Type"] = "application/json"
    req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=25) as r:
            txt = r.read().decode()
            return r.status, (json.loads(txt) if txt.strip()[:1] in ("{", "[") else txt)
    except urllib.error.HTTPError as e:
        txt = e.read().decode()
        try:
            return e.code, json.loads(txt)
        except Exception:
            return e.code, txt
    except Exception as e:
        return 0, str(e)


def mysql(sql):
    r = subprocess.run([MYSQL, "-uroot", "-p123456", "--default-character-set=utf8mb4",
                        "--database=" + DB, "-e", sql], capture_output=True, text=True)
    if r.returncode != 0:
        print("   SQL ERR:", r.stderr.strip()[:200])
    return r.stdout


def query(sql):
    out = mysql(sql)
    lines = [l for l in out.splitlines() if l.strip()]
    return lines


def is_ok(r):
    return isinstance(r, dict) and r.get("code") == 200


def msg(r):
    return (r.get("msg") if isinstance(r, dict) else str(r)) or ""


def check(no, name, cond, detail=""):
    global ok, fail
    if cond:
        ok += 1
    else:
        fail += 1
    print("%2s. [%s] %s  %s" % (no, "PASS" if cond else "FAIL", name, detail))


def login(acc):
    st, r = call("POST", "/auth/login", body={"accountNo": acc, "password": PWD})
    return (r.get("data") or {}).get("token") if is_ok(r) else None


def lineup_state(match_id, team_id):
    rows = query("SELECT user_id,lineup_status FROM d32_lineup WHERE match_id=%d AND team_id=%d ORDER BY user_id;" % (match_id, team_id))
    body = "\n".join(rows[1:])
    return body


def status_set(match_id, team_id):
    rows = query("SELECT lineup_status FROM d32_lineup WHERE match_id=%d AND team_id=%d;" % (match_id, team_id))
    return sorted(set(r.strip() for r in rows[1:] if r.strip()))


print("=" * 80)
print("教练阵容跨队污染修复验证")
print("=" * 80)

# ---- 清理并构造场景 ----
mysql("DELETE FROM d32_lineup WHERE match_id IN (5,6);")
# team1 用真实名单且未停赛的 11 人（5,1002-1011），全首发；team3 用 1041/1042 作替补干扰草稿
team1_users = [5] + list(range(1002, 1012))   # 共 11 人，均已避开停赛
vals = ",".join("(5,1,%d,1,'位置%d',0)" % (u, i) for i, u in enumerate(team1_users, 1))
vals += ",(5,3,1041,0,'替补',0),(5,3,1042,0,'替补',0)"
mysql("INSERT INTO d32_lineup (match_id,team_id,user_id,start_flag,position,lineup_status) VALUES " + vals + ";")

t_coach = login("COA001")   # COA001 管 team1
if not t_coach:
    print("教练登录失败，终止")
    raise SystemExit(1)

# 1. 提交：修复前应因 team3 的 1041 报「不在本队名单」而失败；修复后成功
st, r = call("POST", "/m08/lineup/submit", t_coach, {"match_id": 5})
check(1, "提交本队阵容成功（未被对方草稿污染）", is_ok(r), "code=%s %s" % (r.get("code"), msg(r)[:50]))

# 2. 提交后 team1 应全部锁定、team3 仍是草稿
check(2, "本队阵容已锁定(status=1)", status_set(5, 1) == ["1"], "team1状态=%s" % status_set(5, 1))
check(3, "对方草稿未被篡改(仍status=0)", status_set(5, 3) == ["0"], "team3状态=%s" % status_set(5, 3))

# 3. 把 team3 也置为已提交，再撤回，验证只撤本队
mysql("UPDATE d32_lineup SET lineup_status=1 WHERE match_id=5 AND team_id=3;")
st, r = call("POST", "/m08/lineup/withdraw", t_coach, {"match_id": 5})
check(4, "撤回本队阵容成功", is_ok(r), "code=%s %s" % (r.get("code"), msg(r)[:50]))
check(5, "本队已撤回(status=0)", status_set(5, 1) == ["0"], "team1状态=%s" % status_set(5, 1))
check(6, "对方已提交阵容未被误撤(仍status=1)", status_set(5, 3) == ["1"], "team3状态=%s" % status_set(5, 3))

# 4. 非参赛方比赛（match6: team2 vs team4，与 team1 无关）应被拦
st, r = call("POST", "/m08/lineup/submit", t_coach, {"match_id": 6})
check(7, "非参赛方提交被拦下", (not is_ok(r)) and "参赛方" in msg(r), "code=%s %s" % (r.get("code"), msg(r)[:50]))
st, r = call("POST", "/m08/lineup/withdraw", t_coach, {"match_id": 6})
check(8, "非参赛方撤回被拦下", (not is_ok(r)) and "参赛方" in msg(r), "code=%s %s" % (r.get("code"), msg(r)[:50]))

# ---- 清理 ----
mysql("DELETE FROM d32_lineup WHERE match_id IN (5,6);")

print("-" * 80)
print("合计: %d PASS / %d FAIL" % (ok, fail))
raise SystemExit(0 if fail == 0 else 1)

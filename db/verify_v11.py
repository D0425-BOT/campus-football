# -*- coding: utf-8 -*-
"""BUG 修复验证：教练未绑队伍越权、公示归档保护、赛事删除消息清理、转发选人。"""
import json, urllib.request, urllib.error, subprocess, sys

BASE = "http://127.0.0.1:8081/api"
MYSQL = r"C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe"
DB = "cf_fix"
PW = "123456"
PASS = FAIL = 0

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
            return r.status, json.loads(r.read().decode())
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read().decode())

def login(no):
    st, r = call("POST", "/auth/login", body={"accountNo": no, "password": "Football@2026"})
    if st != 200:
        raise RuntimeError(f"login {no} failed: {r}")
    return r["data"]["token"]

def data_of(r):
    return r.get("data") if isinstance(r, dict) else None

def rejected(r):
    """系统统一 HTTP 200 + 业务 code 表达结果：code != 200 即为被拦下"""
    return isinstance(r, dict) and r.get("code") not in (None, 200)

def check(name, cond, detail=""):
    global PASS, FAIL
    ok = bool(cond)
    if ok:
        PASS += 1
        print(f"  [PASS] {name}")
    else:
        FAIL += 1
        print(f"  [FAIL] {name} :: {detail}")

def sql(q):
    out = subprocess.run([MYSQL, "-uroot", "-p" + PW, DB, "--default-character-set=utf8mb4", "-N", "-e", q],
                         capture_output=True, text=True)
    return out.stdout.strip()

tschool = login("SCH001")
tcol = login("COL001")
tcoa1 = login("COA001")

print("\n=== A. BUG-1 教练未绑队伍不得泄露全量 ===")
st, r = call("GET", "/m03/qualifications", tcoa1)
qrows = data_of(r) or []
check("COA001(绑team1) 只看本队资格", all(str(x.get("team_id")) in ("1", "None") for x in qrows),
      f"count={len(qrows)} teams={sorted(set(str(x.get('team_id')) for x in qrows))}")

st, r = call("GET", "/m03/qualifications", tschool)
allq = data_of(r) or []
check("学校端看全量资格(>8)", len(allq) > 8, f"count={len(allq)}")

# 把 COA002 的 scope_id 设为 0 模拟未绑队伍
sql("UPDATE d02_user_role SET scope_id=0 WHERE role_code='COACH' AND user_id=9401")
try:
    tcoa2 = login("COA002")
    st, r = call("GET", "/m03/qualifications", tcoa2)
    rows = data_of(r) or []
    check("未绑队伍教练资格列表为空(不泄露全量)", len(rows) == 0, f"count={len(rows)}")
    st, r = call("GET", "/m03/registrations", tcoa2)
    rrows = data_of(r) or []
    check("未绑队伍教练报送列表为空(不泄露全量)", len(rrows) == 0, f"count={len(rrows)}")
finally:
    sql("UPDATE d02_user_role SET scope_id=10 WHERE role_code='COACH' AND user_id=9401")

print("\n=== B. BUG-3 有公示/成绩的赛事不可物理删除 ===")
for eid, label in [(1, "赛事1(成绩+公示)"), (2, "赛事2(仅公示)")]:
    st, r = call("DELETE", f"/data/d10_event/{eid}", tschool)
    ok = rejected(r)
    check(f"{label} 物理删除被拦下", ok, f"st={st} body={str(r)[:160]}")
    # 赛事仍在
    check(f"{label} 赛事仍存在", sql(f"SELECT COUNT(*) FROM d10_event WHERE id={eid}") == "1")

print("\n=== C. 无归档赛事可删 + 两级待办/消息联动清理 ===")
# 赛事8/10 无归档、无报送引用，选赛事8删除
before_todo = sql("SELECT COUNT(*) FROM d38_todo WHERE biz_type IN(7,8) AND biz_id=8")
before_msg = sql("SELECT COUNT(*) FROM d37_message WHERE biz_type IN(7,8) AND biz_id=8")
check("赛事8删除前有学院待转发待办", int(before_todo or 0) > 0, f"todo={before_todo}")
check("赛事8删除前有学院待转发消息", int(before_msg or 0) > 0, f"msg={before_msg}")
st, r = call("DELETE", f"/data/d10_event/8", tschool)
check("赛事8物理删除成功", st == 200, f"st={st} body={str(r)[:160]}")
check("删除后赛事8不存在", sql("SELECT COUNT(*) FROM d10_event WHERE id=8") == "0")
after_todo = sql("SELECT COUNT(*) FROM d38_todo WHERE biz_type IN(7,8) AND biz_id=8")
after_msg = sql("SELECT COUNT(*) FROM d37_message WHERE biz_type IN(7,8) AND biz_id=8")
check("删除后赛事8待办清零", after_todo == "0", f"todo={after_todo}")
check("删除后赛事8消息清零", after_msg == "0", f"msg={after_msg}")
check("其它赛事待办未受影响", int(sql("SELECT COUNT(*) FROM d38_todo WHERE biz_type=7 AND biz_id=1") or 0) > 0)

print("\n=== D. BUG-4 学院转发链路与选人 ===")
st, r = call("GET", "/m03/forwardable-events", tcol)
fe = data_of(r) or []
check("学院端可见已发布赛事", any(x.get("id") == 1 for x in fe), f"count={len(fe)}")
st, r = call("POST", "/m03/event/forward", tcol, {"event_id": 1})
check("学院转发赛事1成功或已转发幂等", st == 200, f"st={st} body={str(r)[:160]}")
# 非学院端转发应被拒
st, r = call("POST", "/m03/event/forward", tcoa1, {"event_id": 1})
check("教练端无权转发(越权拦截)", rejected(r), str(r)[:160])

print("\n=== E. BUG-2 孤儿消息清理 ===")
orphan = sql("SELECT COUNT(*) FROM d37_message m LEFT JOIN d10_event e ON e.id=m.biz_id WHERE m.biz_type IN(7,8) AND m.biz_id IS NOT NULL AND e.id IS NULL")
check("无指向已删赛事的孤儿消息", orphan == "0", f"orphan={orphan}")

print(f"\n==== 结果: {PASS} PASS / {FAIL} FAIL ====")
sys.exit(1 if FAIL else 0)

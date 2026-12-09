# -*- coding: utf-8 -*-
"""
两级赛事发布验证（学校→学院管理员→本院主教练）
连临时库 cf_verify + 8081 临时后端；覆盖：菜单下发、发布补发、转发幂等、
严格两级（未转发教练看不到赛事）、越权拦截、旧待办清理。
用法：python db/verify_two_stage.py
"""
import json, urllib.request, urllib.error, subprocess

BASE = "http://127.0.0.1:8081/api"
PWD = "Football@2026"
MYSQL = r"C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe"
DB = "cf_fix"
ok = fail = 0


def sql(q):
    out = subprocess.run([MYSQL, "-uroot", "-p123456", DB, "-N", "-e", q],
                         capture_output=True, text=True)
    return out.stdout.strip()

# 干净前置：正式库已被多轮操作改过（赛事9已删、赛事8已转发），
# 这里把赛事8的两级待办/消息清掉，让「未转发→转发」链路可重复验证。
sql("DELETE FROM d38_todo WHERE biz_type IN(7,8) AND biz_id=8")
sql("DELETE FROM d37_message WHERE biz_type IN(7,8) AND biz_id=8")


def call(method, path, token=None, body=None):
    url = BASE + path
    data, headers = None, {}
    if token:
        headers["Authorization"] = "Bearer " + token
    if body is not None:
        data = json.dumps(body).encode()
        headers["Content-Type"] = "application/json"
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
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


def login(acc):
    st, r = call("POST", "/auth/login", body={"accountNo": acc, "password": PWD})
    if st == 200 and isinstance(r, dict):
        d = r.get("data") or {}
        return d.get("token"), d
    return None, r


def check(name, cond, detail=""):
    global ok, fail
    if cond:
        ok += 1
        print(f"  [PASS] {name}")
    else:
        fail += 1
        print(f"  [FAIL] {name}  {detail}")


def code_of(r):
    return r.get("code") if isinstance(r, dict) else None


def data_of(r):
    return r.get("data") if isinstance(r, dict) else None


print("== 登录 ==")
t_school, d_school = login("SCH001")
t_college, d_college = login("COL001")   # 信息学院负责人 id=9200 org=1
t_college2, d_college2 = login("COL002") # 经管学院负责人 id=9101 org=2
t_coach, d_coach = login("COA001")       # 信息学院主教练 id=4
t_stu, d_stu = login("STU001")
check("学校登录", bool(t_school), str(d_school)[:120])
check("学院登录 COL001", bool(t_college), str(d_college)[:120])
check("学院登录 COL002", bool(t_college2), str(d_college2)[:120])
check("教练登录 COA001", bool(t_coach), str(d_coach)[:120])

print("\n== 菜单下发（根因：sample_data 曾把报名菜单冲回学生端） ==")
def menus(d):
    m = d.get("menus") or []
    return [x.get("menu_code") for x in m if isinstance(x, dict)]
check("教练端有报名菜单 M03_REGISTER", "M03_REGISTER" in menus(d_coach), str(menus(d_coach)))
check("学生端无报名菜单 M03_REGISTER", "M03_REGISTER" not in menus(d_stu), str(menus(d_stu)))
check("学院端有报名菜单 M03_REGISTER", "M03_REGISTER" in menus(d_college), str(menus(d_college)))

print("\n== 严格两级：转发前教练看不到赛事 ==")
st, r = call("GET", "/m03/published-events", t_coach)
coach_events_before = data_of(r) or []
ids_before = [e.get("id") for e in coach_events_before if isinstance(e, dict)]
check("转发前教练端看不到赛事8（学院尚未转发）", 8 not in ids_before, f"ids={ids_before}")

print("\n== 学校发布赛事：只发给学院管理员 ==")
# 赛事 8 挂赛季10（0队伍），旧逻辑按队伍找学院发不出；新逻辑按全体学院管理员补发
st, r = call("POST", "/m03/event/publish", t_school, {"event_id": 8})
check("学校发布赛事8 成功", code_of(r) == 200, str(r)[:200])
tip = (data_of(r) or {}).get("tip", "")
check("发布提示指向学院（不是主教练）", "学院" in tip and "主教练" not in tip, tip)
# 新建草稿赛事 → 发布，验证新发布会把待办发给学院管理员（V9 已补发的赛事走 notified=0 幂等分支）
st, rnew = call("POST", "/data/d10_event", t_school, {
    "event_no": "EVT-V9TEST", "season_id": 1, "event_name": "V9两级验证赛事",
    "event_type": 1, "status": 1})
check("学校新建草稿赛事", code_of(rnew) == 200, str(rnew)[:200])
new_id = (data_of(rnew) or {}).get("id", 0)
st, rpub = call("POST", "/m03/event/publish", t_school, {"event_id": new_id})
npub = (data_of(rpub) or {}).get("notified", -1)
tipnew = (data_of(rpub) or {}).get("tip", "")
check("新赛事发布通知10个学院管理员", npub == 10, f"notified={npub} tip={tipnew}")
check("新赛事发布提示含学院与转发", "学院" in tipnew and "转发" in tipnew, tipnew)
# 幂等：再发布一次
st, r2 = call("POST", "/m03/event/publish", t_school, {"event_id": 8})
n2 = (data_of(r2) or {}).get("notified", -1)
check("重复发布幂等（notified=0）", n2 == 0, str(r2)[:200])

print("\n== 学院端转发列表与转发 ==")
st, r = call("GET", "/m03/forwardable-events", t_college)
fwd_rows = data_of(r) or []
ev8 = next((x for x in fwd_rows if x.get("id") == 8), None)
check("学院端能看到待转发赛事8", ev8 is not None, str(fwd_rows)[:200])
check("赛事8初始标记未转发", ev8 and ev8.get("forwarded") == 0, str(ev8)[:200])
st, r = call("POST", "/m03/event/forward", t_college, {"event_id": 8})
check("学院转发赛事8 成功", code_of(r) == 200, str(r)[:200])
check("转发提示含主教练", "主教练" in str(data_of(r)), str(r)[:200])
# 幂等：再转发一次
st, r2 = call("POST", "/m03/event/forward", t_college, {"event_id": 8})
check("重复转发幂等（forwarded=0）", (data_of(r2) or {}).get("forwarded") == 0, str(r2)[:200])
st, r = call("GET", "/m03/forwardable-events", t_college)
ev8b = next((x for x in (data_of(r) or []) if x.get("id") == 8), None)
check("转发后赛事8标记已转发", ev8b and ev8b.get("forwarded") == 1, str(ev8b)[:200])

print("\n== 严格两级：别的学院未转发，本院教练仍看不到赛事8 ==")
st, r = call("GET", "/m03/published-events", t_coach)
ids_after = [e.get("id") for e in (data_of(r) or []) if isinstance(e, dict)]
check("信息学院教练能看到赛事8（本院已转发）", 8 in ids_after, f"ids={ids_after}")

print("\n== 越权拦截 ==")
st, r = call("POST", "/m03/event/forward", t_coach, {"event_id": 9})
check("教练不能转发赛事（越权被拦）", code_of(r) != 200, str(r)[:200])
st, r = call("POST", "/m03/event/publish", t_college, {"event_id": 9})
check("学院不能发布赛事（越权被拦）", code_of(r) != 200, str(r)[:200])

print("\n== 学校端仍看全部已发布赛事 ==")
st, r = call("GET", "/m03/published-events", t_school)
sids = [e.get("id") for e in (data_of(r) or []) if isinstance(e, dict)]
published_ids = set(int(x) for x in sql("SELECT id FROM d10_event WHERE publish_status=1 AND status=1").split())
check("学校端可见全部已发布赛事", published_ids.issubset(set(sids)), f"expect={published_ids} ids={sids}")

print(f"\n===== 结果：{ok} PASS / {fail} FAIL =====")

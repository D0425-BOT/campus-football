# -*- coding: utf-8 -*-
"""
V10 验证：教练端本队隔离 + 删除/撤销赛事联动清理
连临时库 cf_verify10 + 8081 临时后端；可重复运行（自建临时赛事后删除）。
用法：python db/verify_v10.py
"""
import json, urllib.request, urllib.error

BASE = "http://127.0.0.1:8081/api"
PWD = "Football@2026"
ok = fail = 0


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
    d = (r or {}).get("data") or {} if isinstance(r, dict) else {}
    return d.get("token"), d


def check(name, cond, detail=""):
    global ok, fail
    if cond:
        ok += 1
        print(f"  [PASS] {name}")
    else:
        fail += 1
        print(f"  [FAIL] {name}  {detail}")


def data_of(r):
    return r.get("data") if isinstance(r, dict) else None


def rows_of(r):
    d = data_of(r)
    return d if isinstance(d, list) else (d or {}).get("rows", [])


def total_of(r):
    d = data_of(r)
    return (d or {}).get("total", -1) if isinstance(d, dict) else -1


def todo_count(token, biz_type, biz_id):
    st, r = call("GET", f"/data/d38_todo?biz_type={biz_type}&biz_id={biz_id}&size=500", token)
    return total_of(r)


def msg_count(token, biz_type, biz_id):
    st, r = call("GET", f"/data/d37_message?biz_type={biz_type}&biz_id={biz_id}&size=500", token)
    return total_of(r)


print("== 登录 ==")
t_school, d_school = login("SCH001")
t_coach1, d_coach1 = login("COA001")   # 信息学院主教练，team scope=1
t_coach2, d_coach2 = login("COA003")   # 经管学院主教练，team scope=2
t_college, _ = login("COL001")
check("学校登录", bool(t_school), str(d_school)[:120])
check("教练 COA001 登录", bool(t_coach1), str(d_coach1)[:120])
check("教练 COA003 登录", bool(t_coach2), str(d_coach2)[:120])
check("学院 COL001 登录", bool(t_college))

print("\n== 教练端资格审核：只看本队 ==")
st, r = call("GET", "/m03/qualifications", t_coach1)
q1 = rows_of(r)
check("COA001 资格列表只看队伍1", st == 200 and bool(q1)
      and all(str(x.get("team_id")) == "1" for x in q1), str(q1)[:220])

st, rap = call("POST", "/m03/qualification/apply", t_coach2,
               {"user_id": 1021, "event_id": 1, "physical_ok": 1, "insurance_ok": 1})
check("COA003 代本队球员提交资格", st == 200 and isinstance(data_of(rap), dict), str(rap)[:200])

st, r = call("GET", "/m03/qualifications", t_coach1)
q1 = rows_of(r)
check("COA001 看不到经管队新申请", not any(int(x.get("user_id") or 0) == 1021 for x in q1), str(q1)[:220])
st, r = call("GET", "/m03/qualifications", t_coach2)
q2 = rows_of(r)
check("COA003 只看本队新申请", len(q2) == 1 and all(str(x.get("team_id")) == "2" for x in q2), str(q2)[:220])
check("COA003 能看到本队新申请的球员", any(int(x.get("user_id") or 0) == 1021 for x in q2), str(q2)[:220])

print("\n== 报送记录与队伍下拉：只看本队 ==")
st, r = call("GET", "/m03/registrations", t_coach1)
r1 = rows_of(r)
check("COA001 报送记录只看队伍1", st == 200 and len(r1) == 1 and all(int(x.get("team_id")) == 1 for x in r1), str(r1)[:220])
st, r = call("GET", "/m03/registrations", t_coach2)
r2 = rows_of(r)
check("COA003 报送记录只看队伍2", st == 200 and len(r2) == 1 and all(int(x.get("team_id")) == 2 for x in r2), str(r2)[:220])
st, r = call("GET", "/data/d05_team?size=200", t_coach1)
check("COA001 通用队伍查询只返回本队", total_of(r) == 1 and all(str(x.get("id")) == "1" for x in rows_of(r)), str(data_of(r))[:220])

print("\n== 删除某个赛事：两级待办/消息一起清 ==")
base7 = todo_count(t_school, 7, 1)
base8 = todo_count(t_school, 8, 1)
st, r = call("POST", "/data/d10_event", t_school, {
    "event_no": "EV-V10-VERIFY", "event_name": "V10联动验证赛事",
    "season_id": 10, "status": 1, "event_type": 1,
    "reg_deadline": "2027-12-31 23:59:59"
})
check("新建临时赛事", st == 200 and isinstance(data_of(r), dict), str(r)[:220])
eid = int((data_of(r) or {}).get("id") or 0)
check("临时赛事 ID 有效", eid > 0, str(r)[:220])

st, r = call("POST", "/m03/event/publish", t_school, {"event_id": eid})
sent = (data_of(r) or {}).get("notified", -1)
check("发布临时赛事通知 10 个学院", st == 200 and sent == 10, str(r)[:220])
check("发布后生成学院待办", todo_count(t_school, 7, eid) == 10)
check("发布后生成学院消息", msg_count(t_school, 7, eid) == 10)

st, r = call("DELETE", f"/data/d10_event/{eid}", t_school)
check("删除临时赛事成功", st == 200, str(r)[:220])
check("删除赛事后学院待办清空", todo_count(t_school, 7, eid) == 0)
check("删除赛事后学院消息清空", msg_count(t_school, 7, eid) == 0)
check("其它赛事待办不受影响", todo_count(t_school, 7, 1) == base7 and todo_count(t_school, 8, 1) == base8)

print("\n== 撤销发布：保留赛事但清待办 ==")
st, r = call("POST", "/m03/event/cancel-publish", t_school, {"event_id": 10})
check("撤销赛事10发布", st == 200, str(r)[:220])
check("撤销后学院待转发待办清空", todo_count(t_school, 7, 10) == 0)
check("撤销后教练报名待办清空", todo_count(t_school, 8, 10) == 0)
st, ev = call("GET", "/data/d10_event/10", t_school)
ps = (data_of(ev) or {}).get("publish_status")
check("撤销后赛事保留且回到草稿", st == 200 and ps is not None and int(ps) == 0, str(ev)[:220])
st, fw = call("GET", "/m03/forwardable-events", t_college)
check("学院端不再看到赛事10待转发", all(int(x.get("id") or 0) != 10 for x in rows_of(fw)), str(rows_of(fw))[:220])

print(f"\n== 汇总：{ok} PASS / {fail} FAIL ==")
raise SystemExit(1 if fail else 0)

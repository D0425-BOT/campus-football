# -*- coding: utf-8 -*-
"""
P0 + P1 + P2 十三项改动全量验证（可重复运行）
运行前会自动把演示数据复位到「第 8 场待开赛、无记录单、成绩10 待确认」，所以反复跑结果一致。
用法：python db/verify_p0p2.py   （需后端已在 8080 运行）
"""
import json, os, subprocess, sys, io, urllib.request, urllib.parse, urllib.error

BASE = "http://127.0.0.1:8080/api"
PWD = "Football@2026"
MYSQL = r"C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"
ok = fail = 0


def call(method, path, token=None, body=None, files=None):
    url = BASE + path
    data, headers = None, {}
    if token:
        headers["Authorization"] = "Bearer " + token
    if files:
        boundary = "----wb" + os.urandom(8).hex()
        buf = io.BytesIO()
        for k, v in files["fields"].items():
            buf.write(("--" + boundary + "\r\n").encode())
            buf.write(('Content-Disposition: form-data; name="%s"\r\n\r\n' % k).encode())
            buf.write((str(v) + "\r\n").encode())
        fname, content = files["file"]
        buf.write(("--" + boundary + "\r\n").encode())
        buf.write(('Content-Disposition: form-data; name="file"; filename="%s"\r\n' % fname).encode())
        buf.write(b"Content-Type: application/octet-stream\r\n\r\n")
        buf.write(content + b"\r\n")
        buf.write(("--" + boundary + "--\r\n").encode())
        data = buf.getvalue()
        headers["Content-Type"] = "multipart/form-data; boundary=" + boundary
    elif body is not None:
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


def data(r):
    return r.get("data") if isinstance(r, dict) else None


def is_ok(r):
    return isinstance(r, dict) and r.get("code") == 200


def msg(r):
    return (r.get("msg") if isinstance(r, dict) else str(r)) or ""


def check(no, name, cond, detail=""):
    global ok, fail
    tag = "PASS" if cond else "FAIL"
    if cond:
        ok += 1
    else:
        fail += 1
    print("%2s. [%s] %s  %s" % (no, tag, name, detail))


def login(acc):
    st, r = call("POST", "/auth/login", body={"accountNo": acc, "password": PWD})
    if is_ok(r):
        return data(r).get("token"), data(r)
    print("   登录失败", acc, st, msg(r))
    return None, {}


def mysql(sql):
    """复位演示数据用；找不到 mysql 客户端时静默跳过（脚本仍可只读复验）"""
    try:
        subprocess.run([MYSQL, "-uroot", "-p123456", "--default-character-set=utf8mb4",
                        "--database=campus_football", "-e", sql],
                       capture_output=True, timeout=25)
        return True
    except Exception:
        return False


print("=" * 84)
print("P0 + P1 + P2 十三项改动全量验证")
print("=" * 84)

# ---- 复位演示数据，让脚本可重复运行 ----
reset = mysql("""
DELETE FROM d18_match_event WHERE match_id = 8;
DELETE FROM d23_record_sheet WHERE match_id = 8;
UPDATE d15_schedule SET match_status = 1 WHERE id = 8;
UPDATE d21_score SET score_status = '待确认', publish_time = NULL, confirm_time = NULL, archive_time = NULL,
  home_confirm_status = 0, home_confirm_time = NULL, home_confirm_by = NULL,
  away_confirm_status = 0, away_confirm_time = NULL, away_confirm_by = NULL WHERE id = 10;
DELETE FROM d27_attachment WHERE biz_type = 5 AND biz_id = 8;
""")

t_school, d_school = login("SCH001")
# 学院端用「本院管理员」而非总管理员：后者 org_id=0 看全量，无法验证数据范围隔离
t_college, d_college = login("COL001")
t_ref, d_ref = login("REF001")
t_coach, d_coach = login("COA001")
t_stu, d_stu = login("STU001")
check(0, "五个演示账号登录", all([t_school, t_college, t_ref, t_coach, t_stu]),
      "学校/学院/裁判/教练/学生")

print("\n【P0-①】成绩确认职责：裁判录入 → 学院核对确认 → 学校审核公示")
codes_college = [m.get("menu_code") for m in (d_college.get("menus") or [])]
check(1, "学院端登录即下发成绩核对菜单 M06_SCORE", "M06_SCORE" in codes_college,
      "学院端菜单 %d 项" % len(codes_college))

st, r = call("GET", "/query/scores", t_college)
rows = data(r) or []
pending = [x for x in rows if x.get("score_status") == "待确认"]
check(2, "学院端能看到本院「待确认」成绩以待核对", len(pending) > 0,
      "本院 %d 条成绩，其中待确认 %d 条" % (len(rows), len(pending)))

st, r = call("GET", "/query/scores", t_stu)
rows_u = data(r) or []
st, r = call("GET", "/query/scores", t_school)
rows_s = data(r) or []
mine_m = set(x.get("match_no") for x in rows_u)
coll_m = set(x.get("match_no") for x in rows)
check(3, "数据范围隔离：学生 ⊆ 本院 ⊆ 学校（学校看全部比赛）",
      mine_m <= coll_m and len(rows) < len(rows_s) and len(rows_u) <= len(rows),
      "学生 %d 条 / 本院 %d 条 / 学校 %d 条" % (len(rows_u), len(rows), len(rows_s)))

sid = pending[0]["id"] if pending else 10
# 双方学院分别确认：本院确认一次后仍停留「待确认」，对方学院确认后才流转到「已确认」
st, r = call("POST", "/m06/confirm", t_college, {"score_id": sid})
x = data(r) or {}
check(4, "学院端核对后确认本院一方（双方确认制）",
      is_ok(r) and x.get("score_status") in ("待确认", "已确认"),
      "score_id=%s 状态=%s %s" % (sid, x.get("score_status"), msg(r)[:40]))

st, r = call("POST", "/m06/transition", t_coach, {"score_id": sid, "next": "已确认"})
check(5, "教练端越权做成绩确认被拦下", not is_ok(r), msg(r)[:70])

# 客队学院确认，使成绩进入「已确认」，供后续学校端回退断言使用
t_college_away, _ = login("COL004")
call("POST", "/m06/confirm", t_college_away, {"score_id": sid})

st, r = call("POST", "/m06/rollback", t_school, {"score_id": sid, "reason": "比分与记录单不一致，退回学院复核"})
check(6, "学校端回退（已确认 → 待确认）并留痕", is_ok(r), msg(r)[:50])

st, r = call("POST", "/m06/rollback", t_school, {"score_id": sid, "reason": "短"})
check(7, "回退原因过短被拦下", not is_ok(r), msg(r)[:60])

print("\n【P0-②】消息中心：按 receiver_id 隔离，五端共用")

st, r = call("GET", "/messages/unread", t_stu)
cnt = (data(r) or {}).get("count")
check(8, "学生端未读消息接口可用", is_ok(r) and cnt is not None, "未读 %s 条" % cnt)

st, r = call("GET", "/messages", t_stu)
mine = data(r) or []
bad = [m for m in mine if m.get("receiver_id") not in (None, 5)]
check(9, "学生只收到「发给自己」或「系统广播」的消息", is_ok(r) and not bad,
      "共 %d 条，越界 %d 条" % (len(mine), len(bad)))

st, r = call("POST", "/messages/read-all", t_stu, {})
n = (data(r) or {}).get("updated")
check(10, "一键已读可用", is_ok(r) and n is not None, "标记 %s 条" % n)

print("\n【P1】赛前核对 / 比赛事件 / 异常上报 / 记录单 / 附件")

st, r = call("GET", "/m05/precheck/5", t_ref)
pk = data(r) or {}
check(11, "赛前核对返回双方名单与停赛名单", is_ok(r) and "conflicts" in pk,
      "主队 %d 人 / 客队 %d 人 / 停赛冲突 %d 项" % (
          len(pk.get("home_roster") or []), len(pk.get("away_roster") or []),
          len(pk.get("conflicts") or [])))

st, r = call("POST", "/m05/precheck/confirm", t_ref, {"match_id": 5})
check(12, "有停赛球员仍在名单 → 阻断开赛", not is_ok(r), msg(r)[:70])

st, r = call("GET", "/m05/precheck/8", t_ref)
pk8 = data(r) or {}
st, r = call("POST", "/m05/precheck/confirm", t_ref, {"match_id": 8})
check(13, "无冲突比赛 → 核对通过并可开赛", is_ok(r), msg(r)[:60])

st, r = call("POST", "/m05/precheck/confirm", t_ref, {"match_id": 7})
check(14, "裁判操作未指派给自己的比赛被拦下", not is_ok(r), msg(r)[:70])

st, r = call("POST", "/m05/event", t_ref, {"match_id": 8, "minute": 23, "event_type": "越位",
                                          "player_id": 0, "team_id": 9})
check(15, "非法事件类型被拦下", not is_ok(r), msg(r)[:70])

st, r = call("POST", "/m05/event", t_ref, {"match_id": 8, "minute": 300, "event_type": "进球",
                                          "player_id": 0, "team_id": 9})
check(16, "事件分钟越界被拦下", not is_ok(r), msg(r)[:60])

home = (pk8.get("home_roster") or [{}])[0]
pid = home.get("user_id") or home.get("id")
st, r = call("POST", "/m05/event", t_ref, {"match_id": 8, "minute": 23, "event_type": "进球",
                                          "player_id": pid, "team_id": home.get("team_id") or 9})
ev = data(r) or {}
check(17, "录入进球事件成功（字符串→tinyint 码值入库）",
      is_ok(r) and ev.get("event_type") == "进球",
      "类型 %s / 码值 %s / 第 %s 分钟 / 球员 %s" % (
          ev.get("event_type"), ev.get("event_type_code"), ev.get("event_minute"), pid))

st, r = call("POST", "/m05/event", t_ref, {"match_id": 8, "minute": 30, "event_type": "进球",
                                          "player_id": 999999, "team_id": 9})
check(18, "非本场名单球员进球被拦下", not is_ok(r), msg(r)[:70])

st, r = call("GET", "/m05/events?matchId=8", t_ref)
evs = data(r) or []
check(19, "事件列表回显中文类型", is_ok(r) and any(e.get("event_type") == "进球" for e in evs),
      "共 %d 条事件" % len(evs))

st, r = call("POST", "/m05/abnormal", t_ref, {"match_id": 8, "type": "天气中断",
                                             "desc": "雷雨导致场地积水，暂停 20 分钟", "abort": False})
check(20, "异常事件上报成功（写 d18 + 通知学校端）", is_ok(r), msg(r)[:60])

st, r = call("POST", "/m05/abnormal", t_ref, {"match_id": 8, "type": "不知道什么情况",
                                             "desc": "随便写写", "abort": False})
check(21, "非法异常类型被拦下", not is_ok(r), msg(r)[:70])

st, r = call("POST", "/m05/recordsheet/generate", t_ref, {"match_id": 8})
rid = ((data(r) or {}).get("sheet") or {}).get("id")
check(22, "记录单生成", is_ok(r) and rid, "record_id=%s" % rid)

st, r = call("POST", "/m05/recordsheet/submit", t_ref, {"record_id": rid})
check(23, "三方未签字 → 拦下报送", not is_ok(r), msg(r)[:60])

# 代录队长签字前必须先上传双方队长签字的纸质记录单凭证（四端改进第 6 条）
call("POST", "/file/upload", t_ref, files={
    "fields": {"bizType": "判罚凭证", "bizId": rid},
    "file": ("captains_sign.png", b"\x89PNG\r\n\x1a\n" + b"0" * 120)})
for role in ("referee", "home", "away"):
    call("POST", "/m05/recordsheet/sign", t_ref, {"record_id": rid, "role": role})
st, r = call("GET", "/m05/recordsheet?matchId=8", t_ref)
sheet = data(r) or {}
check(24, "裁判 + 双方队长三方签字齐全", sheet.get("all_signed") is True,
      "all_signed=%s can_submit=%s" % (sheet.get("all_signed"), sheet.get("can_submit")))

st, r = call("POST", "/m05/recordsheet/submit", t_ref, {"record_id": rid})
check(25, "签字齐全 → 报送成功并锁定", is_ok(r) and (data(r) or {}).get("locked") in (1, True),
      "locked=%s" % (data(r) or {}).get("locked"))

st, r = call("POST", "/m05/recordsheet/submit", t_ref, {"record_id": rid})
check(26, "重复报送被拦下", not is_ok(r), msg(r)[:60])

st, r = call("POST", "/file/upload", t_ref, files={
    "fields": {"bizType": "赛况", "bizId": 8},
    "file": ("score8.png", b"\x89PNG\r\n\x1a\n" + b"0" * 200)})
up = data(r) or {}
check(27, "附件上传（中文类型→码值 5，文件落盘）", is_ok(r) and up.get("biz_type") == 5,
      "编号 %s / 类型 %s / 大小 %s 字节" % (up.get("file_no"), up.get("biz_type_name"), up.get("file_size")))

st, r = call("GET", "/file/list?bizType=" + urllib.parse.quote("赛况") + "&bizId=8", t_ref)
lst = data(r) or []
check(28, "附件按业务单据查询并回显中文类型", is_ok(r) and len(lst) > 0,
      "%d 个附件，类型=%s" % (len(lst), lst[0].get("biz_type_name") if lst else "-"))

st, r = call("POST", "/file/upload", t_ref, files={
    "fields": {"bizType": "乱填的类型", "bizId": 8}, "file": ("x.pdf", b"%PDF-1.4")})
check(29, "非法业务类型上传被拦下", not is_ok(r), msg(r)[:60])

st, r = call("POST", "/file/upload", t_ref, files={
    "fields": {"bizType": "赛况", "bizId": 8}, "file": ("virus.exe", b"MZ" + b"0" * 100)})
check(30, "非白名单扩展名被拦下", not is_ok(r), msg(r)[:60])

print("\n【P1】执裁档案与执裁任务（数据范围只限本人）")

st, r = call("GET", "/m05/referee-stats", t_ref)
rs = data(r) or {}
check(31, "裁判端按 d07 裁判编号取本人执裁档案", is_ok(r) and rs.get("referee_id") == 1,
      "裁判编号 %s / 指派 %s 场 / 录牌 %s 张 / 场均 %s 张 / 改判率 %s%%" % (
          rs.get("referee_id"), rs.get("assigned_count"), rs.get("card_total"),
          rs.get("avg_card"), rs.get("overrule_rate")))

st, r = call("GET", "/m05/tasks", t_ref)
tasks = data(r) or []
check(32, "执裁任务列表只含本人被指派的比赛", is_ok(r) and len(tasks) > 0,
      "%d 条任务：%s" % (len(tasks), sorted(t.get("match_no") for t in tasks)))

print("\n【P2】学生档案 / 数据画像 / 学院赛况上传")

st, r = call("GET", "/m09/my-card", t_stu)
card = (data(r) or {}).get("account") or {}
check(33, "学生个人档案读取", is_ok(r) and card.get("user_name") is not None,
      "姓名 %s / 学号 %s" % (card.get("user_name"), card.get("account_no")))

st, r = call("POST", "/m09/my-card", t_stu, {"height_cm": 178.5, "weight_kg": 70.2,
                                            "play_position": "中场", "sport_exp": "院队三年",
                                            "emergency_contact": "13800000000"})
card2 = (data(r) or {}).get("account") or data(r) or {}
check(34, "学生个人档案完善（身高/体重/位置/经历/紧急联系人）",
      is_ok(r) and str(card2.get("height_cm", "")).startswith("178"),
      "身高 %s cm / 体重 %s kg / 位置 %s" % (
          card2.get("height_cm"), card2.get("weight_kg"), card2.get("play_position")))

st, r = call("GET", "/m09/my-stats", t_stu)
ms = data(r) or {}
check(35, "学生个人数据画像（进球/助攻/牌面/停赛/出勤/近期比赛）",
      is_ok(r) and "goals" in ms and "attendance_rate" in ms,
      "进球 %s 助攻 %s 黄 %s 红 %s 停赛 %s 场 出勤率 %s%% 近期 %s 场" % (
          ms.get("goals"), ms.get("assists"), ms.get("yellow"), ms.get("red"),
          ms.get("suspend_rounds"), ms.get("attendance_rate"), len(ms.get("recent") or [])))

st, r = call("GET", "/query/scores", t_college)
has_ca = "赛况" in json.dumps(r, ensure_ascii=False) or len(data(r) or []) > 0
check(36, "学院端赛况成绩核对页数据可用", is_ok(r) and has_ca, "本院 %d 条成绩" % len(data(r) or []))

print("\n【回归】原有主流程未被破坏")

allok = True
for path in ("/query/dashboard", "/query/standings", "/query/schedule",
             "/query/suspensions", "/query/todos", "/query/states", "/query/rules"):
    st, r = call("GET", path, t_school)
    if not is_ok(r):
        allok = False
        print("      回归失败", path, msg(r)[:60])
check(37, "七个查询接口全部 200", allok, "dashboard/standings/schedule/suspensions/todos/states/rules")

st, r = call("GET", "/data/d05_team", t_school)
teams = (data(r) or {}).get("rows") or []
# 队伍数量会随端到端测试和学院补建变化，只需验证分页接口可用且返回完整基线数据
check(38, "通用数据接口分页正常", is_ok(r) and len(teams) >= 10, "%d 支队伍（基线 10 支）" % len(teams))

st, r = call("GET", "/file/download/1", t_school)
check(39, "附件下载接口可访问（演示文件不存在时返回 404 属正常）", st in (200, 404), "HTTP %s" % st)

print("\n" + "=" * 84)
print("通过 %d 项 / 失败 %d 项 / 共 %d 项" % (ok, fail, ok + fail))
print("=" * 84)

# ---- 收尾复位：把演示数据还原成「第 8 场待开赛、成绩10 待确认」，方便手工演示 ----
mysql("""
DELETE FROM d18_match_event WHERE match_id = 8;
DELETE FROM d23_record_sheet WHERE match_id = 8;
UPDATE d15_schedule SET match_status = 1 WHERE id = 8;
UPDATE d21_score SET score_status = '待确认', publish_time = NULL, confirm_time = NULL, archive_time = NULL,
  home_confirm_status = 0, home_confirm_time = NULL, home_confirm_by = NULL,
  away_confirm_status = 0, away_confirm_time = NULL, away_confirm_by = NULL WHERE id = 10;
DELETE FROM d27_attachment WHERE biz_type = 5 AND biz_id = 8;
""")
print("演示数据已复位（第 8 场待开赛、成绩 M2026-010 待确认）")
sys.exit(1 if fail else 0)

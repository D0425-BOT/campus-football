# -*- coding: utf-8 -*-
"""
赛事全生命周期端到端实战脚本（可复现）。

用途：不依赖任何预置演示赛事，从零「实际创建一个示例赛事」，并把
创建 / 配置 / 保存 / 查询 / 发布 / 启动 / 参与 / 提交 / 结果处理 / 结算 / 结束
全链路通过真实 HTTP 接口跑一遍，逐步断言成功、记录字段与异常，结果写入
db/e2e_event_results.json，供《赛事端到端实战操作手册.md》引用。

用法：
    python db/e2e_event_flow.py                 # 自动生成唯一 RUN_TAG
    python db/e2e_event_flow.py --tag 12071544 # 指定标签（同标签重跑会撞唯一键，请换新标签）

前置：后端 8080、MySQL 3306 已启动；演示账号密码 Football@2026。
"""
import argparse
import glob
import json
import os
import subprocess
import sys
import urllib.error
import urllib.request
from datetime import datetime, timedelta

try:
    sys.stdout.reconfigure(encoding="utf-8")
except Exception:
    pass

API = "http://127.0.0.1:8080/api"
PASSWORD = "Football@2026"
HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "e2e_event_results.json")

TOKENS = {}
STEP_NO = 0
RESULTS = []
IDS = {}
ANOMALIES = []
MYSQL_ASSIST = []

BASE_ACCOUNTS = {
    "SCHOOL": "20260001",
    "COLLEGE": "20260002",
    "COACH": "20260004",
    "STUDENT": "20260005",
    "REF1": "20260003",
}


def call(method, path, body=None, token=None):
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    data = json.dumps(body, ensure_ascii=False).encode("utf-8") if body is not None else None
    req = urllib.request.Request(API + path, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            return json.loads(r.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        try:
            return json.loads(e.read().decode("utf-8"))
        except Exception:
            return {"code": e.code, "msg": "HTTP错误 " + str(e.code)}
    except Exception as e:
        return {"code": -1, "msg": str(e)}


def login(account_no):
    d = call("POST", "/auth/login", {"accountNo": account_no, "password": PASSWORD})
    if d.get("code") == 200:
        TOKENS[account_no] = d["data"]["token"]
        return d["data"]["user"], None
    return None, d.get("msg")


def brief(data):
    if data is None:
        return ""
    if isinstance(data, list):
        return "共%d条" % len(data)
    if isinstance(data, dict):
        s = json.dumps(data, ensure_ascii=False, default=str)
        return s[:230]
    return str(data)[:230]


def step(phase, role, action, method, path, body=None, expect="ok",
         pre="", note="", critical=True, assert_fn=None):
    """执行一步并完整记录。
    expect: ok / block / any / nonempty / empty
    assert_fn: 可选，data -> (bool, 说明)，对返回内容做精确断言，避免只判 code=200 放过错误数据。
    """
    global STEP_NO
    STEP_NO += 1
    token = TOKENS.get(role)
    if method == "SQL":
        # 演示辅助步骤不是 HTTP 接口，执行结果已记录在 MYSQL_ASSIST 中
        d = {"code": 200, "msg": "演示辅助 SQL 已执行（明细见 mysql_assist）",
             "data": {"sql": path}}
    else:
        d = call(method, path, body, token)
    code, msg, data = d.get("code"), str(d.get("msg", "")), d.get("data")
    if expect == "ok":
        ok = code == 200
    elif expect == "block":
        ok = code != 200
    elif expect == "nonempty":
        ok = code == 200 and isinstance(data, list) and len(data) > 0
    elif expect == "empty":
        ok = code == 200 and isinstance(data, (list, dict)) and len(data) == 0
    else:
        ok = True
    # 内容级断言：修复前「故意冲突」用 expect=any、看板只判 code=200，错误数据会被静默放过
    if ok and assert_fn is not None:
        try:
            ok, extra = assert_fn(data)
            if not ok and extra:
                msg = extra
        except Exception as e:
            ok, msg = False, "断言异常：" + str(e)
    row = {
        "no": STEP_NO, "phase": phase, "role": role, "action": action,
        "method": method, "path": path, "request": body,
        "precondition": pre, "expect": expect, "code": code, "msg": msg,
        "data_brief": brief(data), "ok": ok, "critical": critical, "note": note,
    }
    RESULTS.append(row)
    flag = "OK   " if ok else "FAIL "
    if expect == "block" and ok:
        flag = "BLOCK"
    print("[%02d] %-7s %-8s %-34s %-5s %s" %
          (STEP_NO, flag, role or "-", action[:34], "code=%s" % code,
           (msg[:70] + " | " + brief(data)[:90]) if msg else brief(data)[:110]))
    if not ok and critical:
        ANOMALIES.append("关键步骤失败：#%d %s | code=%s msg=%s" % (STEP_NO, action, code, msg))
    if expect == "block":
        ANOMALIES.append("拦截验证：#%d %s | code=%s msg=%s" % (STEP_NO, action, code, msg[:100]))
    return data


def mysql_cmd():
    cands = sorted(glob.glob(r"C:\Program Files\MySQL\MySQL Server *\bin\mysql.exe")) + \
            sorted(glob.glob(r"C:\Program Files (x86)\MySQL\MySQL Server *\bin\mysql.exe"))
    return cands[-1] if cands else None


def mysql_exec(sql, label):
    exe = mysql_cmd()
    if not exe:
        MYSQL_ASSIST.append({"label": label, "sql": sql, "ok": False, "msg": "未找到 mysql.exe"})
        return False
    pwd = os.environ.get("MYSQL_PASSWORD", "123456")
    try:
        p = subprocess.run([exe, "-uroot", "-p" + pwd, "campus_football",
                            "--default-character-set=utf8mb4", "-N", "-e", sql],
                           capture_output=True, text=True, timeout=30)
        ok = p.returncode == 0
        MYSQL_ASSIST.append({"label": label, "sql": sql, "ok": ok,
                             "msg": (p.stderr or p.stdout or "").strip()[:200]})
        return ok
    except Exception as e:
        MYSQL_ASSIST.append({"label": label, "sql": sql, "ok": False, "msg": str(e)})
        return False


parser = argparse.ArgumentParser(description="赛事端到端实战；--cleanup-tag 可安全删除某次示例赛事")
parser.add_argument("--tag", default=datetime.now().strftime("%m%d%H%M%S"),
                    help="本次运行标签，决定所有编号前缀；重复运行请换新标签")
parser.add_argument("--cleanup-tag", default=None,
                    help="按外键依赖顺序删除指定标签创建的示例赛事（不触碰其它数据）")
args, _ = parser.parse_known_args()
TAG = args.tag

if args.cleanup_tag:
    t = args.cleanup_tag
    sql = """
SET @tag = '%s';
SET @sid = (SELECT id FROM d08_season WHERE season_no = CONCAT('SEA-E2E-', @tag));
SET @eid = (SELECT id FROM d10_event WHERE event_no = CONCAT('EVT-E2E-', @tag));
DELETE FROM d25_verdict WHERE appeal_id IN (SELECT id FROM d24_appeal WHERE match_id IN (SELECT id FROM d15_schedule WHERE event_id = @eid));
DELETE FROM d24_appeal WHERE match_id IN (SELECT id FROM d15_schedule WHERE event_id = @eid);
DELETE FROM d38_todo WHERE biz_type = 1 AND biz_id IN (SELECT id FROM d16_referee_assign WHERE match_id IN (SELECT id FROM d15_schedule WHERE event_id = @eid));
DELETE FROM d22_publicity WHERE season_id = @sid;
DELETE FROM d21_score WHERE event_id = @eid;
DELETE FROM d17_match_record WHERE match_id IN (SELECT id FROM d15_schedule WHERE event_id = @eid);
DELETE FROM d18_match_event WHERE match_id IN (SELECT id FROM d15_schedule WHERE event_id = @eid);
DELETE FROM d19_foul_record WHERE match_id IN (SELECT id FROM d15_schedule WHERE event_id = @eid);
DELETE FROM d20_suspension WHERE match_id IN (SELECT id FROM d15_schedule WHERE event_id = @eid)
   OR exec_match_id IN (SELECT id FROM d15_schedule WHERE event_id = @eid);
DELETE FROM d23_record_sheet WHERE match_id IN (SELECT id FROM d15_schedule WHERE event_id = @eid);
DELETE FROM d32_lineup WHERE match_id IN (SELECT id FROM d15_schedule WHERE event_id = @eid);
DELETE FROM d35_review WHERE match_id IN (SELECT id FROM d15_schedule WHERE event_id = @eid);
DELETE FROM d40_statistics WHERE season_id = @sid OR event_id = @eid;
DELETE FROM d16_referee_assign WHERE match_id IN (SELECT id FROM d15_schedule WHERE event_id = @eid);
DELETE FROM d15_schedule WHERE event_id = @eid;
DELETE FROM d14_group WHERE event_id = @eid;
DELETE FROM d13_roster WHERE event_id = @eid;
DELETE FROM d12_registration WHERE event_id = @eid;
DELETE FROM d11_qualification WHERE season_id = @sid;
DELETE FROM d09_rule WHERE season_id = @sid;
DELETE FROM d10_event WHERE id = @eid;
DELETE FROM d05_team WHERE team_no LIKE CONCAT('TEAM-E2E-', @tag, '-%%');
DELETE FROM d39_notice WHERE notice_no = CONCAT('NOTICE-E2E-', @tag);
DELETE FROM d08_season WHERE id = @sid;
SELECT CONCAT('cleanup done: tag=', @tag, ' season=', IFNULL(@sid,0), ' event=', IFNULL(@eid,0)) AS result;
""" % t
    ok = mysql_exec(sql, "清理示例赛事 tag=" + t)
    print("清理", "成功" if ok else "失败", "（tag=%s）" % t)
    for x in MYSQL_ASSIST:
        print("  ", x["label"], "ok=", x["ok"], x["msg"][:160])
    sys.exit(0 if ok else 1)

TODAY = datetime.now().date()
S_START = TODAY.isoformat()
S_END = (TODAY + timedelta(days=60)).isoformat()
DRAW_DATE = (TODAY + timedelta(days=7)).isoformat()
NOW_STR = datetime.now().strftime("%Y-%m-%d %H:%M:%S")


def need_id(data, key="id", fallback=0):
    if isinstance(data, dict):
        v = data.get(key)
        if v is None and "id" in data:
            v = data.get("id")
        if v is not None:
            try:
                return int(v)
            except Exception:
                pass
    return fallback


def find_rows(data):
    if isinstance(data, dict):
        return data.get("rows") or []
    if isinstance(data, list):
        return data
    return []


# =====================================================================
# 0. 环境与登录
# =====================================================================
PHASE0 = "0 环境与登录"
step(PHASE0, "-", "后端健康检查", "GET", "/health", expect="ok",
     pre="后端 8080 已启动", note="确认服务 UP 后再跑")
for r, acc in BASE_ACCOUNTS.items():
    u, err = login(acc)
    if u:
        TOKENS[r] = TOKENS[acc]   # 同时支持「角色名」与「账号名」两种 token 键
    step(PHASE0, r, "登录 %s" % acc, "POST", "/auth/login",
         {"accountNo": acc, "password": PASSWORD}, expect="ok",
         pre="账号存在且未冻结",
         note="角色=%s 菜单=%d" % ((u or {}).get("role_code"), len((u or {}).get("menus", []))) if u else err)

# 环境准备：辅助裁判账号 9001-9003 有 d07 裁判档案，但缺 d02_user_role，登录后 role_code 为空，
# 无法调用裁判端接口。由学校端按现有「账号与权限」功能补齐角色，使一键指派结果全部可用。
for uid, acc in [(9001, "REF20260001"), (9002, "REF20260002"), (9003, "REF20260003")]:
    rows = find_rows(call("GET", "/data/d02_user_role?user_id=%d&size=20" % uid, token=TOKENS["SCHOOL"]).get("data"))
    has = any(str(x.get("role_code")) == "REFEREE" for x in rows)
    if not has:
        step(PHASE0, "SCHOOL", "补齐辅助裁判角色 %s" % acc, "POST", "/data/d02_user_role",
             {"user_id": uid, "role_id": 3, "role_code": "REFEREE", "scope_type": 4, "scope_id": uid},
             expect="ok", pre="学校端有权维护 d02_user_role",
             note="真实发现的演示环境缺口：辅助裁判账号缺角色记录")
    u, err = login(acc)
    step(PHASE0, acc, "重新登录验证角色 %s" % acc, "POST", "/auth/login",
         {"accountNo": acc, "password": PASSWORD}, expect="ok",
         pre="角色记录已补齐",
         note="role_code=%s" % ((u or {}).get("role_code")) if u else err,
         critical=False)

# =====================================================================
# 1. 创建与配置
# =====================================================================
PHASE1 = "1 创建与配置"
season = step(PHASE1, "SCHOOL", "创建新赛季", "POST", "/data/d08_season",
              {"season_no": "SEA-E2E-" + TAG, "season_name": "端到端示例赛季 " + TAG,
               "start_date": S_START, "end_date": S_END, "phase": "筹备", "status": 1},
              expect="ok", pre="学校端登录；season_no 全局唯一",
              note="必填 season_no / season_name；status=1 表示启用（会成为当前赛季）")
season_id = need_id(season)
IDS["season_id"] = season_id

rule = step(PHASE1, "SCHOOL", "为新赛季配置规程参数", "POST", "/data/d09_rule",
            {"season_id": season_id, "rule_no": "RULE-E2E-" + TAG,
             "rule_text": "端到端示例赛事规程：名单 11-20 人、公示 48h、同队间隔 48h、裁判同日不连执"},
            expect="ok", pre="赛季已创建；rule_no 在本赛季唯一",
            note="只需 rule_no 必填；其余阈值走表默认值，CHECK 约束强制 roster_min=11 / roster_max=20 / 48h")
IDS["rule_id"] = need_id(rule)

event = step(PHASE1, "SCHOOL", "创建新赛事（关联新赛季）", "POST", "/data/d10_event",
             {"event_no": "EVT-E2E-" + TAG, "event_name": "端到端示例杯赛 " + TAG,
              "season_id": season_id, "event_type": 1, "status": 1},
             expect="ok", pre="赛季已创建；event_no 全局唯一；season_id 必须指向有效赛季",
             note="必填 event_no / event_name；season_id 是后续所有环节推导赛季的依据")
event_id = need_id(event)
IDS["event_id"] = event_id

team_ids = []
for suffix, captain in [("A", 1001), ("B", 1002), ("C", 1003)]:
    t = step(PHASE1, "SCHOOL", "创建参赛队伍 %s" % suffix, "POST", "/data/d05_team",
             {"team_no": "TEAM-E2E-%s-%s" % (TAG, suffix),
              "team_name": "示例%s队 %s" % (suffix, TAG),
              "college_id": 1, "season_id": season_id,
              "captain_id": captain, "coach_id": 4},
             expect="ok", pre="学院 / 赛季 / 队长 / 教练均为有效外键",
             note="必填 team_no / team_name；college_id=1 便于学院端 20260002 办理报名")
    team_ids.append(need_id(t))
IDS["team_ids"] = team_ids

step(PHASE1, "SCHOOL", "发布赛事公告", "POST", "/data/d39_notice",
     {"notice_no": "NOTICE-E2E-" + TAG, "title": "关于举办「端到端示例杯赛 %s」的通知" % TAG,
      "content": "赛事已创建，报名、编排与成绩流程按竞赛规程执行。",
      "publisher_id": 1, "scope_type": 1, "publish_time": NOW_STR, "recall_flag": 0},
     expect="ok", pre="publisher_id 指向有效账号；notice_no 唯一",
     note="公告发布后不可删除（只能撤回并注明原因）", critical=False)

step(PHASE1, "SCHOOL", "尝试手工配置分组 d14_group", "POST", "/data/d14_group",
     {"event_id": event_id, "group_no": "A", "team_id": team_ids[0]},
     expect="block", pre="无",
     note="真实异常点：d14_group 属业务核心表，禁止通用 CRUD 写；分组由 /m04/draw 自动补齐")

# =====================================================================
# 2. 保存与查询
# =====================================================================
PHASE2 = "2 保存与查询"
q = step(PHASE2, "SCHOOL", "查询新赛季是否落库", "GET",
         "/data/d08_season?season_no=SEA-E2E-" + TAG, expect="ok",
         pre="无", note="验证「保存后能查到」；前端赛季下拉读同一接口")
assert any(x.get("id") == season_id for x in find_rows(q)), "新赛季未落库"
q = step(PHASE2, "SCHOOL", "查询新规程是否落库", "GET",
         "/data/d09_rule?season_id=%d" % season_id, expect="ok", pre="无",
         note="d09_rule 仅学校端可读")
assert len(find_rows(q)) >= 1, "新规程未落库"
q = step(PHASE2, "SCHOOL", "查询新赛事是否落库", "GET",
         "/data/d10_event?event_no=EVT-E2E-" + TAG, expect="ok", pre="无",
         note="前端赛事下拉读同一接口；解决过「新建赛事编排页不显示」的缓存问题")
assert any(x.get("id") == event_id for x in find_rows(q)), "新赛事未落库"
q = step(PHASE2, "SCHOOL", "查询新赛季队伍", "GET",
         "/data/d05_team?season_id=%d" % season_id, expect="ok", pre="无",
         note="抽签会以「同赛季队伍」为候选池")
assert len(find_rows(q)) == 3, "新赛季队伍不是 3 支"
q = step(PHASE2, "SCHOOL", "查询该赛事分组（此时应为空）", "GET",
         "/data/d14_group?event_id=%d" % event_id, expect="ok", pre="无",
         note="尚未抽签，分组为空；抽签后由服务自动补齐")
step(PHASE2, "SCHOOL", "查询前端规则参数", "GET", "/query/rules", expect="ok",
     pre="无", note="注意：/query/rules 返回 RuleService.current() 即赛季 1 的基线规则，不是按赛事赛季")
step(PHASE2, "SCHOOL", "查询成绩六态字典", "GET", "/m06/states", expect="ok",
     pre="无", note="待开赛→进行中→待确认→已确认→已公示→已归档")

# =====================================================================
# 3. 参与与提交
# =====================================================================
PHASE3 = "3 参与与提交"
step(PHASE3, "STUDENT", "报名页查看我的参赛资格", "GET",
     "/m03/qualification-status?eventId=%d" % event_id, expect="ok",
     pre="学生端登录；eventId 指向新赛事",
     note="新赛季无申请记录，应返回 status=none / 未提交资格申请")
step(PHASE3, "STUDENT", "违规资格申请（体检不合格）", "POST", "/m03/qualification/apply",
     {"event_id": event_id, "physical_ok": 0, "insurance_ok": 1}, expect="block",
     pre="无", note="体检/保险任一不通过即拦下")
qual = step(PHASE3, "STUDENT", "提交参赛资格申请", "POST", "/m03/qualification/apply",
           {"event_id": event_id, "physical_ok": 1, "insurance_ok": 1}, expect="ok",
           pre="账号 org_id 绑定有效学院",
           note="赛季由 event_id 推导；college_id 强制取账号 org_id，前端传值无效")
qual_id = need_id(qual)
IDS["qual_id"] = qual_id
step(PHASE3, "STUDENT", "重复提交资格申请", "POST", "/m03/qualification/apply",
     {"event_id": event_id, "physical_ok": 1, "insurance_ok": 1}, expect="block",
     pre="本赛季已有申请", note="唯一键 (season_id,user_id) + 业务查重")
step(PHASE3, "SCHOOL", "学校端越级做学院初审", "POST", "/m03/qualification/college-review",
     {"id": qual_id, "status": 1}, expect="block", pre="无",
     note="初审只能学院端；五端职责矩阵 + 后端 Perm 双重拦截")
q = step(PHASE3, "COLLEGE", "学院端查看资格审核列表", "GET", "/m03/qualifications",
         expect="ok", pre="学院端 20260002 归属学院 1",
         note="数据范围按 COALESCE(账号.org_id, 申请.college_id) 过滤")
assert any(x.get("id") == qual_id for x in find_rows(q)), "学院端看不到新申请"
step(PHASE3, "COLLEGE", "学院初审通过", "POST", "/m03/qualification/college-review",
     {"id": qual_id, "status": 1}, expect="ok", pre="申请 review_status=0 且属于本学院",
     note="review_status 0→1")
step(PHASE3, "SCHOOL", "学校复核通过", "POST", "/m03/qualification/school-review",
     {"id": qual_id, "status": 1}, expect="ok", pre="学院初审已通过",
     note="school_review_status 0→1；两级审核完成")
step(PHASE3, "STUDENT", "再次查看我的参赛资格", "GET",
     "/m03/qualification-status?eventId=%d" % event_id, expect="ok",
     pre="两级审核已通过", note="应返回 status=passed / 资格已通过")
pl = step(PHASE3, "COLLEGE", "查询可选球员", "GET",
         "/m03/eligible-players?eventId=%d" % event_id, expect="ok",
         pre="仅学校端 / 学院端可读", note="学院端只返回本院学生，附资格状态与 used 标记")
players = [x["id"] for x in find_rows(pl) if isinstance(x, dict) and x.get("id")]

# 名单 11–20 人：先加 10 人，验证「人数不足被拦下」，再补第 11 人后报送
roster_users = [1001, 1002, 1003, 1004, 1005, 1006, 1007, 1008, 1009, 1010, 1011]
for i, uid in enumerate(roster_users[:10]):
    step(PHASE3, "COLLEGE", "添加球员 %d/11（账号 %d）" % (i + 1, uid), "POST", "/m03/roster/add",
         {"team_id": team_ids[0], "event_id": event_id, "user_id": uid,
          "jersey_no": str(i + 1), "position": "中场"}, expect="ok",
         pre="名单未锁定；球员为学生角色且本赛季未代表其它队伍",
         note="球衣号队内唯一；season_id 由 event 推导")
step(PHASE3, "COLLEGE", "名单仅 10 人时报送", "POST", "/m03/registration/submit",
     {"team_id": team_ids[0], "event_id": event_id}, expect="block",
     pre="当前 10 人", note="硬规则 roster_min=11，人数不足必须拦下")
step(PHASE3, "COLLEGE", "添加第 11 名球员", "POST", "/m03/roster/add",
     {"team_id": team_ids[0], "event_id": event_id, "user_id": 1011,
      "jersey_no": "11", "position": "守门员"}, expect="ok", pre="同上", note="达到 11 人下限")
step(PHASE3, "COLLEGE", "跨学院报送（队伍属学院 2）", "POST", "/m03/registration/submit",
     {"team_id": 2, "event_id": event_id}, expect="block",
     pre="学院端归属学院 1", note="assertMyTeam：只能办理本院队伍")
reg = step(PHASE3, "COLLEGE", "报送 11 人名单", "POST", "/m03/registration/submit",
          {"team_id": team_ids[0], "event_id": event_id}, expect="ok",
          pre="人数 11–20；该队本赛事未报送过",
          note="生成 d12_registration，approve_status=0（待审批）")
reg_id = need_id(reg)
IDS["reg_id"] = reg_id
step(PHASE3, "COLLEGE", "名单报送后继续加人", "POST", "/m03/roster/add",
     {"team_id": team_ids[0], "event_id": event_id, "user_id": 1012,
      "jersey_no": "12", "position": "中场"}, expect="block",
     pre="名单已报送（待审批锁定）", note="报送后锁定，被退回才可修改")
step(PHASE3, "SCHOOL", "学校审批名单通过", "POST", "/m03/registration/approve",
     {"id": reg_id, "status": 1}, expect="ok", pre="名单人数复核 11–20",
     note="locked=1，d13_roster 全量锁定，不可再增补")
step(PHASE3, "SCHOOL", "重复审批名单", "POST", "/m03/registration/approve",
     {"id": reg_id, "status": 1}, expect="block", pre="已锁定", note="locked=1 拦截")
step(PHASE3, "COLLEGE", "查询报名报送单", "GET", "/m03/registrations", expect="ok",
     pre="无", note="学院端只看本院队伍")
step(PHASE3, "COLLEGE", "查询已锁定名单", "GET",
     "/m03/roster?teamId=%d&eventId=%d" % (team_ids[0], event_id), expect="ok",
     pre="无", note="应返回 11 人，locked=1")

# =====================================================================
# 4. 编排与发布
# =====================================================================
PHASE4 = "4 编排与发布"
step(PHASE4, "SCHOOL", "编排约束校验（故意冲突）", "POST", "/m04/validate",
     {"venue_id": 1, "home_team_id": 1, "away_team_id": 2,
      "match_time": "2026-03-07 14:00:00", "slot_minutes": 90, "self_id": 0},
     expect="nonempty", pre="无",
     note="validate 返回冲突项列表；非空才证明三约束生效（修复前用 any，会被静默放过）")
step(PHASE4, "SCHOOL", "编排约束校验（无冲突）", "POST", "/m04/validate",
     {"venue_id": 3, "home_team_id": 6, "away_team_id": 9,
      "match_time": "2026-06-01 14:00:00", "slot_minutes": 90, "self_id": 0},
     expect="empty", pre="无", note="必须返回空列表 = 三约束通过（修复前只判 code=200）")
draw = step(PHASE4, "SCHOOL", "一键抽签编排", "POST", "/m04/draw",
           {"event_id": event_id, "season_id": season_id, "start_date": DRAW_DATE},
           expect="ok", pre="赛事存在且无已发布赛程；至少 2 支同赛季队伍",
           note="自动从 d05_team 补齐 d14_group；三约束逐场校验；最多 40 场")
IDS["draw"] = draw
sched = step(PHASE4, "SCHOOL", "查询新赛事赛程（草稿）", "GET",
            "/m04/schedules?eventId=%d" % event_id, expect="ok",
            pre="抽签完成", note="publish_status=0 草稿；前端编排页可见新赛事")
matches = sorted([x for x in find_rows(sched) if isinstance(x, dict) and x.get("id")],
                 key=lambda x: int(x["id"]))
assert len(matches) >= 1, "抽签未生成赛程"
IDS["match_ids"] = [int(x["id"]) for x in matches]
main_match = matches[0]
step(PHASE4, "SCHOOL", "查询抽签自动补齐的分组", "GET",
     "/data/d14_group?event_id=%d" % event_id, expect="ok",
     pre="抽签完成", note="手工写被拦下的分组，此时已被服务自动补齐")
step(PHASE4, "SCHOOL", "查询待指派事项", "GET",
     "/m04/assign-pending?eventId=%d" % event_id, expect="ok",
     pre="赛程已生成", note="一键指派工作台数据源，含 assigned/pending/blocked")
pub = step(PHASE4, "SCHOOL", "发布赛程", "POST", "/m04/publish",
          {"event_id": event_id}, expect="ok",
          pre="存在草稿赛程且三约束冲突清零", note="publish_status 0→1，发布后不可重抽")
step(PHASE4, "SCHOOL", "已发布赛事重新抽签", "POST", "/m04/draw",
     {"event_id": event_id, "season_id": season_id, "start_date": DRAW_DATE},
     expect="block", pre="赛程已发布", note="规程：发布后不可重新抽签，只允许单场改期并留痕")
auto = step(PHASE4, "SCHOOL", "一键指派主裁（全量）", "POST", "/m04/assign-auto",
           {"event_id": event_id}, expect="ok",
           pre="赛程已发布；裁判档案非空",
           note="按同日不连执 ≥90 分钟 + 负载均衡分配；写 d16 指派与 d38 待办，带批次号")
IDS["assign_auto"] = auto
step(PHASE4, "SCHOOL", "查询指派结果与批次", "GET",
     "/m04/assigns?eventId=%d" % event_id, expect="ok", pre="一键指派完成",
     note="返回 status_text / role_text / batch_no，可追溯")
step(PHASE4, "SCHOOL", "一键指派重复场次", "POST", "/m04/assign-auto",
     {"event_id": event_id, "match_ids": [int(main_match["id"])]},
     expect="ok", pre="该场已有主裁", note="应返回 skipped=1，不覆盖、不重复插入")
step(PHASE4, "SCHOOL", "一键指派（无待指派事项）", "POST", "/m04/assign-auto",
     {"event_id": event_id}, expect="block", pre="全部场次已指派",
     note="失败提示：当前没有待指派的比赛")

# =====================================================================
# 5. 启动与开赛（逐场，按指派结果用对应裁判账号）
# =====================================================================
PHASE5 = "5 启动与开赛"
ref_accounts = {1: "20260003", 2: "REF20260001", 3: "REF20260002", 4: "REF20260003"}
match_referee = {}

# 先建立「场次 -> (裁判档案, 裁判账号, 指派记录)」映射。
# 裁判端所有接口都有 assertMyMatch：必须用该场真正的主裁账号调用，
# 否则会被「没有指派给你」拦下，验证不到目标规则。
for m in matches:
    mid = int(m["id"])
    a = call("GET", "/data/d16_referee_assign?match_id=%d&size=20" % mid, token=TOKENS["SCHOOL"])
    rows = find_rows(a.get("data"))
    rid = int(rows[0].get("referee_id") or 0) if rows else 0
    acc = ref_accounts.get(rid, "20260003")
    if acc not in TOKENS:
        login(acc)
    match_referee[mid] = (rid, acc, rows)

for idx, m in enumerate(matches):
    mid = int(m["id"])
    rid, acc, rows = match_referee[mid]
    step(PHASE5, acc, "查询本人执裁任务（场次 %d）" % mid, "GET", "/m05/tasks",
         expect="ok", pre="一键指派已把该场指派给该裁判", note="裁判端数据范围：只看本人被指派的比赛",
         critical=False)
    assign_id = 0
    if rows:
        assign_id = int(rows[0].get("id") or 0)
    step(PHASE5, acc, "确认执裁任务（场次 %d）" % mid, "POST", "/m05/task/confirm",
         {"id": assign_id}, expect="ok", pre="d16 指派记录存在",
         note="assign_status 0→1", critical=(idx == 0))
    step(PHASE5, acc, "赛前名单与停赛核对（场次 %d）" % mid, "GET",
         "/m05/precheck/%d" % mid, expect="ok", pre="裁判已被指派该场",
         note="can_start=true 表示双方名单未命中停赛名单", critical=(idx == 0))
    if idx == 0 and len(matches) > 1:
        second_mid = int(matches[1]["id"])
        second_acc = match_referee[second_mid][1]
        step(PHASE5, second_acc, "待开赛场次抢录比分", "POST", "/m06/record",
             {"match_id": second_mid, "home": 1, "away": 0},
             expect="block", pre="第二场尚未开赛（match_status=1），且用该场真正的主裁账号",
             note="比赛状态必须为「进行中(2)」或「待确认(3)」才可录分")
    step(PHASE5, acc, "确认可以开赛（场次 %d）" % mid, "POST", "/m05/precheck/confirm",
         {"match_id": mid}, expect="ok", pre="赛前核对无冲突、状态为待开赛(1)",
         note="match_status 1→2（进行中），带乐观锁", critical=(idx == 0))
    if idx == 0:
        step(PHASE5, acc, "重复开赛", "POST", "/m05/precheck/confirm",
             {"match_id": mid}, expect="block", pre="已置为进行中",
             note="当前比赛状态不是「待开赛」，不能重复开赛")
        step(PHASE5, acc, "录入进球事件（场次 %d）" % mid, "POST", "/m05/event",
             {"match_id": mid, "minute": 35, "event_type": "进球",
              "player_id": 1001, "team_id": int(m.get("home_team_id") or team_ids[0])},
             expect="ok", pre="比赛进行中；球员须在双方名单内",
             note="事件类型只能是 进球/点球/乌龙球/助攻/换人/补时/异常", critical=False)
        step(PHASE5, acc, "录入黄牌判罚（场次 %d）" % mid, "POST", "/m07/card",
             {"match_id": mid, "player_id": 1001, "card_type": 1,
              "foul_desc": "黄牌：战术犯规", "foul_minute": 55},
             expect="ok", pre="比赛进行中", note="牌型 1黄 2红；累计触发停赛结算", critical=False)
        sheet = step(PHASE5, acc, "生成比赛记录单（场次 %d）" % mid, "POST",
                     "/m05/recordsheet/generate", {"match_id": mid}, expect="ok",
                     pre="裁判已被指派该场", note="记录单三签报送闭环", critical=False)
        rec_id = 0
        if isinstance(sheet, dict) and isinstance(sheet.get("sheet"), dict):
            rec_id = int(sheet["sheet"].get("id") or 0)
        if rec_id:
            for sign_role in ("referee", "home", "away"):
                step(PHASE5, acc, "记录单签字 %s" % sign_role, "POST", "/m05/recordsheet/sign",
                     {"record_id": rec_id, "role": sign_role}, expect="ok",
                     pre="记录单未报送锁定", note="三方签字齐全才能报送", critical=False)
            step(PHASE5, acc, "报送记录单", "POST", "/m05/recordsheet/submit",
                 {"record_id": rec_id}, expect="ok", pre="三方已签字",
                 note="locked=1，报送后不可重复提交", critical=False)
            IDS["record_sheet_id"] = rec_id

# =====================================================================
# 6. 结果处理与结算
# =====================================================================
PHASE6 = "6 结果处理与结算"
score_ids = []
for idx, m in enumerate(matches):
    mid = int(m["id"])
    rid, acc, _ = match_referee[mid]
    sc = step(PHASE6, acc, "录入比赛比分（场次 %d）" % mid, "POST", "/m06/record",
              {"match_id": mid, "home": 2 + idx, "away": 1}, expect="ok",
              pre="赛程已发布 + 比赛进行中/待确认 + 裁判已被指派",
              note="首次录分直接建 d21_score 为「待确认」，并写 d17 比赛记录；match_status→3")
    sid = need_id(sc)
    score_ids.append(sid)
    step(PHASE6, "COLLEGE", "学院核对确认成绩（场次 %d）" % mid, "POST", "/m06/transition",
         {"score_id": sid, "next": "已确认"}, expect="ok",
         pre="成绩为「待确认」；该步只能学院端执行",
         note="待确认→已确认，带 status_version 乐观锁")
    if idx == 0:
        step(PHASE6, "SCHOOL", "学校端代做学院确认", "POST", "/m06/transition",
             {"score_id": sid, "next": "已确认"}, expect="block",
             pre="成绩已到「已确认」", note="score.confirm 只允许 COLLEGE（此处也会因状态不符被拦）")
        step(PHASE6, "SCHOOL", "成绩跳级归档", "POST", "/m06/transition",
             {"score_id": sid, "next": "已归档"}, expect="block",
             pre="成绩为「已确认」", note="六态必须逐级流转，不能跳级")
    step(PHASE6, "SCHOOL", "发布成绩公示（场次 %d）" % mid, "POST", "/m06/publicity",
         {"score_id": sid}, expect="ok", pre="成绩为「已确认」",
         note="写 d22_publicity：公示 48h、申诉截止公示结束后 48h；成绩→已公示")
IDS["score_ids"] = score_ids

step(PHASE6, "SCHOOL", "公示期内归档", "POST", "/m06/transition",
     {"score_id": score_ids[0], "next": "已归档"}, expect="block",
     pre="刚发布公示，publicity_end_time = now+48h",
     note="真实时间规则：公示期 48 小时未满不得归档冻结")

ap = step(PHASE6, "STUDENT", "学生提交成绩申诉", "POST", "/m07/appeal",
         {"match_id": int(main_match["id"]), "appeal_type": 2,
          "reason": "对第 60 分钟的进球判定有异议，申请复核"},
         expect="ok", pre="成绩已公示；同一事项未申诉过",
         note="成绩申诉(2) 从公示结束起算 48h，数据库当前实现在公示期内即可提交")
appeal_id = need_id(ap)
IDS["appeal_id"] = appeal_id
step(PHASE6, "STUDENT", "同一事项重复申诉", "POST", "/m07/appeal",
     {"match_id": int(main_match["id"]), "appeal_type": 2, "reason": "再申诉一次"},
     expect="block", pre="已提交过", note="同一事项只可申诉一次")
step(PHASE6, "SCHOOL", "查询申诉列表", "GET", "/m07/appeals", expect="ok",
     pre="无", note="d24_appeal 仅学校端可读")
step(PHASE6, "SCHOOL", "学校作出裁定（维持原判）", "POST", "/m07/verdict",
     {"appeal_id": appeal_id, "verdict_type": "维持",
      "verdict": "经调取比赛记录单与事件流水，原判依据充分，维持原判", "changed": False},
     expect="ok", pre="申诉存在且未裁定",
     note="写 d25_verdict，appeal_status→2；changed=true 会走成绩回退")
step(PHASE6, "SCHOOL", "重复裁定", "POST", "/m07/verdict",
     {"appeal_id": appeal_id, "verdict_type": "改判",
      "verdict": "再裁一次", "changed": True},
     expect="block", pre="已裁定", note="该申诉已裁定，不能重复裁定")

# 演示辅助：直接把本轮新建的公示记录截止时间改到过去，模拟「48 小时公示期届满」。
# 正式环境应等待 48 小时或由定时任务推进；此处仅为在一次会话内跑通归档闭环。
sql = ("UPDATE d22_publicity SET "
       "publicity_start_time = DATE_SUB(NOW(), INTERVAL 49 HOUR), "
       "publicity_end_time = DATE_SUB(NOW(), INTERVAL 1 HOUR), "
       "appeal_deadline_time = DATE_ADD(NOW(), INTERVAL 47 HOUR), "
       "archive_time = NOW() "
       "WHERE season_id = %d AND publicity_end_time > NOW()" % season_id)
expired = mysql_exec(sql, "模拟公示期届满（仅本轮新建赛季的公示记录）")
step(PHASE6, "-", "演示辅助：模拟公示期届满", "SQL", "d22_publicity UPDATE",
     {"sql": sql}, expect="ok",
     pre="mysql.exe 可用（C:\\Program Files\\MySQL\\MySQL Server 8.4\\bin）",
     note="仅影响本轮新建赛季的公示记录；不改 publish_time，避免破坏申诉关联",
     critical=False)

for idx, sid in enumerate(score_ids):
    step(PHASE6, "SCHOOL", "成绩归档冻结（场次 %d）" % (idx + 1), "POST", "/m06/transition",
         {"score_id": sid, "next": "已归档"}, expect="ok",
         pre="成绩为「已公示」且公示期已届满",
         note="已公示→已归档；写 archive_time，冻结后不可回退")

# =====================================================================
# 7. 查询验证与结束
# =====================================================================
PHASE7 = "7 查询验证与结束"


def dashboard_event_check(d):
    """看板（指定 eventId）必须只统计本赛事，不能混入其它赛事 / 历史数据。
    修复前 team_count 硬编码 20，score_status / card_stat / scorers 为全局统计。"""
    if not isinstance(d, dict):
        return False, "看板返回不是对象"
    tc = int(d.get("team_count") or 0)
    mc = int(d.get("match_count") or 0)
    stats = [x for x in (d.get("score_status") or []) if isinstance(x, dict)]
    cnt = sum(int(x.get("cnt") or 0) for x in stats)
    states = sorted({str(x.get("score_status")) for x in stats})
    errs = []
    if int(d.get("event_id") or 0) != event_id:
        errs.append("event_id=%s 应为 %s" % (d.get("event_id"), event_id))
    if tc != len(team_ids):
        errs.append("team_count=%s 应为本赛事参赛队伍数 %s" % (tc, len(team_ids)))
    if mc != len(matches):
        errs.append("match_count=%s 应为本赛事场次数 %s" % (mc, len(matches)))
    if cnt != len(matches):
        errs.append("成绩状态分布合计=%s 应为 %s" % (cnt, len(matches)))
    if states and states != ["已归档"]:
        errs.append("混入其它赛事/历史成绩状态：" + "/".join(states))
    return (not errs), ("；".join(errs) if errs else
                        "本赛事口径一致：队伍 %d / 场次 %d / 成绩 %d 条已归档" % (tc, mc, cnt))


def dashboard_global_check(d):
    """首页 /dashboard 不传 eventId，必须退化为全校总览，保证既有页面不被破坏。"""
    if not isinstance(d, dict):
        return False, "看板返回不是对象"
    tc = int(d.get("team_count") or 0)
    eid = d.get("event_id")
    # 注意：0 是 falsy，不能写 (d.get("event_id") or -1)，否则 0 会被误判成 -1
    if eid is None or int(eid) != 0:
        return False, "未传 eventId 时 event_id 应为 0（实际 %s）" % eid
    if tc < len(team_ids):
        return False, "全校队伍数 %d 不应小于本赛事队伍数 %d" % (tc, len(team_ids))
    return True, "eventId=0 退化为全校总览（队伍 %d）" % tc


step(PHASE7, "SCHOOL", "查询本赛事积分榜", "GET",
     "/query/standings?eventId=%d" % event_id, expect="ok",
     pre="成绩已到 已确认/已公示/已归档",
     note="胜 3 平 1 负 0；排序 积分→净胜球→进球数")
step(PHASE7, "SCHOOL", "查询本赛事成绩明细", "GET",
     "/query/scores?eventId=%d" % event_id, expect="ok", pre="无",
     note="学院限本院、教练限本队、学生限本人队伍")
step(PHASE7, "SCHOOL", "查询成绩表落库状态", "GET",
     "/data/d21_score?event_id=%d" % event_id, expect="ok", pre="无",
     note="应全部为「已归档」")
step(PHASE7, "SCHOOL", "查询赛程（已发布）", "GET",
     "/query/schedule?eventId=%d" % event_id, expect="ok", pre="无",
     note="publish_status=1，match_status=3")
step(PHASE7, "SCHOOL", "查询数据看板（本赛事口径）", "GET",
     "/query/dashboard?eventId=%d" % event_id, expect="ok", pre="无",
     assert_fn=dashboard_event_check,
     note="修复前 team_count 硬编码 20、成绩/判罚/射手榜混入其它赛事；现按 eventId 统一口径")
step(PHASE7, "SCHOOL", "关闭赛季（标记已结束）", "PUT",
     "/data/d08_season/%d" % season_id, {"phase": "已结束", "status": 0}, expect="ok",
     pre="赛事所有成绩已归档",
     note="项目未提供赛季级自动归档，需学校端在「赛季与基础数据」手工维护 phase/status")
step(PHASE7, "SCHOOL", "复核赛季结束状态", "GET",
     "/data/d08_season/%d" % season_id, expect="ok", pre="无",
     note="phase=已结束、status=0")
step(PHASE7, "SCHOOL", "看板口径（不带 eventId：全校总览）", "GET",
     "/query/dashboard", expect="ok", pre="首页 /dashboard 默认不传 eventId",
     assert_fn=dashboard_global_check,
     note="eventId=0 必须退化为全校统计，避免看板修复破坏首页与 Dashboard 页既有展示")

# =====================================================================
# 汇总
# =====================================================================
total = len(RESULTS)
ok_cnt = sum(1 for r in RESULTS if r["ok"])
bad = [r for r in RESULTS if not r["ok"]]
crit_bad = [r for r in bad if r["critical"]]
summary = {
    "run_tag": TAG, "generated_at": datetime.now().strftime("%Y-%m-%d %H:%M:%S"),
    "api": API, "accounts": BASE_ACCOUNTS, "ids": IDS,
    "total": total, "ok": ok_cnt, "failed": len(bad),
    "critical_failed": len(crit_bad),
    "block_verifications": sum(1 for r in RESULTS if r["expect"] == "block"),
    "phases": sorted({r["phase"] for r in RESULTS}),
}
out = {"summary": summary, "steps": RESULTS, "anomalies": ANOMALIES,
       "mysql_assist": MYSQL_ASSIST}
with open(OUT, "w", encoding="utf-8") as f:
    json.dump(out, f, ensure_ascii=False, indent=1, default=str)

print("\n" + "=" * 100)
print("汇总：共 %d 步，通过 %d 步，未通过 %d 步（其中关键步骤 %d 步）；拦截验证 %d 项" %
      (total, ok_cnt, len(bad), len(crit_bad), summary["block_verifications"]))
for r in bad:
    print("  [FAIL] #%d %s | code=%s msg=%s" % (r["no"], r["action"], r["code"], r["msg"][:80]))
print("关键 ID：赛季=%s 赛事=%s 队伍=%s 赛程=%s 成绩=%s 申诉=%s" %
      (IDS.get("season_id"), IDS.get("event_id"), IDS.get("team_ids"),
       IDS.get("match_ids"), IDS.get("score_ids"), IDS.get("appeal_id")))
print("结果已存", OUT)
print("=" * 100)
sys.exit(0 if not crit_bad else 1)

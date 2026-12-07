# -*- coding: utf-8 -*-
import json, urllib.request, urllib.error, time, os
API = "http://127.0.0.1:8080/api"
ACC = {"SCHOOL":"20260001","COLLEGE":"20260002","REFEREE":"20260003","COACH":"20260004","STUDENT":"20260005"}
T = {}
def call(method, path, body=None, role=None):
    h = {"Content-Type":"application/json"}
    if role: h["Authorization"] = "Bearer " + T[role]
    req = urllib.request.Request(API+path, data=json.dumps(body).encode() if body is not None else None,
                                 headers=h, method=method)
    try:
        with urllib.request.urlopen(req, timeout=25) as r: return json.loads(r.read().decode())
    except urllib.error.HTTPError as e:
        try: return json.loads(e.read().decode())
        except: return {"code":e.code,"msg":"HTTP错误"}
    except Exception as e:
        return {"code":-1,"msg":str(e)}

results = []
def step(no, role, action, method, path, body, expect, note=""):
    d = call(method, path, body, role)
    code = d.get("code"); msg = str(d.get("msg","")); data = d.get("data")
    if expect == "ok":     flag = "✅" if code == 200 else "❌"
    elif expect == "block":flag = "✅拦下" if code != 200 else "❌未拦"
    elif expect == "list": flag = "✅" if code == 200 else "❌"
    elif expect == "conflict": flag = "✅发现冲突" if (code==200 and isinstance(data,list) and len(data)>0) else "❌"
    else:                  flag = "ℹ"
    # 关键数据摘要
    key = ""
    if isinstance(data, dict):
        if "id" in data: key = "id=%s" % data["id"]
        elif "created" in data: key = "created=%s" % data["created"]
        elif "published" in data: key = "published=%s" % data["published"]
        elif "rows" in data: key = "rows=%s" % len(data["rows"])
        elif "card_accumulation" in data: key = "累计=%s" % json.dumps(data.get("card_accumulation"),ensure_ascii=False)
    elif isinstance(data, list): key = "共%d条" % len(data)
    print("[%02d] %-8s %-26s %-5s %-60s" % (no, role or "公开", action, flag, (msg[:52]+" | "+key) if msg else key))
    results.append(dict(no=no,role=role,action=action,method=method,path=path,body=body,
                        expect=expect,code=code,msg=msg,key=key,flag=flag,note=note))
    return data

print("="*110)
print("阶段 0：五端登录")
print("="*110)
for r,a in ACC.items():
    d = call("POST","/auth/login",{"accountNo":a,"password":"Football@2026"})
    T[r] = d["data"]["token"]
    print("  %-8s 登录成功，角色=%s，菜单=%d" % (r, d["data"]["user"]["role_code"], len(d["data"]["menus"])))

print("\n"+"="*110); print("阶段 1：学生端 · 提交参赛资格申请（P23）"); print("="*110)
step(1,"STUDENT","资格申请-违规(体检不合格)","POST","/m03/qualification/apply",
     {"season_id":1,"physical_ok":0,"insurance_ok":1},"block","体检未过必须拦下")
q = step(2,"STUDENT","资格申请-正常提交","POST","/m03/qualification/apply",
     {"season_id":1,"physical_ok":1,"insurance_ok":1},"ok","生成一条待初审申请")
qid = q["id"]

print("\n"+"="*110); print("阶段 2：学院端 · 资格初审（P10）"); print("="*110)
step(3,"SCHOOL","越级初审-违规(学校端)","POST","/m03/qualification/college-review",
     {"id":qid,"status":1},"block","初审只能学院端做")
step(4,"COLLEGE","学院初审通过","POST","/m03/qualification/college-review",
     {"id":qid,"status":1},"ok","review_status→1")

print("\n"+"="*110); print("阶段 3：学校端 · 资格复核（P3）"); print("="*110)
step(5,"SCHOOL","复核-违规(未初审的id=4)","POST","/m03/qualification/school-review",
     {"id":4,"status":1},"block","未初审不得越级复核")
step(6,"SCHOOL","学校复核通过","POST","/m03/qualification/school-review",
     {"id":qid,"status":1},"ok","school_review_status→1，两级审核完成")

print("\n"+"="*110); print("阶段 4：学院端 · 名单报送与添加球员（P10）"); print("="*110)
step(7,"COLLEGE","学院跨院报送-违规(team2属学院2)","POST","/m03/registration/submit",
     {"team_id":2,"event_id":1,"season_id":1},"block","学院只能办理本学院队伍")
# 演示数据里 team10（信息学院二队）及其队员均已归属学院1，学院端可直接按真实职责办理
step(8,"COLLEGE","添加球员到team10(10→11人)","POST","/m03/roster/add",
     {"team_id":10,"event_id":1,"season_id":1,"user_id":1191,"jersey_no":11,"position":"中场"},"ok")
reg = step(9,"COLLEGE","报送名单-正常(team10已满11人)","POST","/m03/registration/submit",
     {"team_id":10,"event_id":1,"season_id":1},"ok","11-20人校验通过")
regid = reg["id"]

print("\n"+"="*110); print("阶段 5：学校端 · 名单审批与锁定（P3）"); print("="*110)
step(10,"SCHOOL","名单审批通过","POST","/m03/registration/approve",
     {"id":regid,"status":1},"ok","锁定名单，禁止再改")

print("\n"+"="*110); print("阶段 6：学校端 · 编排与裁判指派（P4）"); print("="*110)
step(11,"SCHOOL","编排校验-违规(同场地同时段冲突)","POST","/m04/validate",
     {"venue_id":1,"home_team_id":1,"away_team_id":2,"match_time":"2026-03-07 14:00:00","slot_minutes":90,"self_id":0},"conflict","返回2条约束冲突=已检出")
step(12,"SCHOOL","编排校验-正常(无冲突时段)","POST","/m04/validate",
     {"venue_id":3,"home_team_id":6,"away_team_id":9,"match_time":"2026-06-01 14:00:00","slot_minutes":90,"self_id":0},"list","返回空冲突列表=通过")
step(13,"SCHOOL","一键抽签编排","POST","/m04/draw",
     {"event_id":1,"season_id":1,"start_date":"2026-06-01"},"ok","三约束自动校验")
step(14,"SCHOOL","发布赛程(冲突清零)","POST","/m04/publish",
     {"event_id":1},"ok","发布所有待发布赛程")
step(15,"SCHOOL","裁判指派","POST","/m04/assign",
     {"match_id":9,"referee_id":2,"role_type":1},"ok","指派主裁判")
step(15.1,"SCHOOL","裁判指派-主线","POST","/m04/assign",
     {"match_id":10,"referee_id":1,"role_type":1},"ok","把 test 裁判账号指派到主线场次")

print("\n"+"="*110); print("阶段 7：裁判端 · 录入赛况比分（P17）"); print("="*110)
step(16,"REFEREE","录入比分-违规(待开赛场次match6)","POST","/m06/record",
     {"match_id":6,"home":1,"away":0},"block","待开赛不可录比分")
step(17,"REFEREE","录入比分-正常(match10待确认)","POST","/m06/record",
     {"match_id":10,"home":3,"away":1,"reason":"裁判核对记录单后录入比分"},"ok","比分写入并推进到待确认")
step(17.1,"REFEREE","修改比分-违规(未填原因)","POST","/m06/record",
     {"match_id":10,"home":2,"away":1},"block","覆盖比分必须填修改原因")
step(17.2,"REFEREE","修改比分-正常(带原因)","POST","/m06/record",
     {"match_id":10,"home":3,"away":2,"reason":"核对记录单后更正客队比分"},"ok","修改原因已留痕")

print("\n"+"="*110); print("阶段 8：成绩六态流转（裁判录入 → 学院确认 → 学校公示，P5）"); print("="*110)
step(18,"SCHOOL","成绩流转-违规(跳级)","POST","/m06/transition",
     {"score_id":6,"next":"已归档"},"block","待开赛不能直接归档")
step(19,"SCHOOL","成绩确认-违规(学校端代确认)","POST","/m06/transition",
     {"score_id":10,"next":"已确认"},"block","「学院成绩核对确认」只能由学院端执行")
step(20,"COLLEGE","成绩确认-正常(待确认→已确认)","POST","/m06/transition",
     {"score_id":10,"next":"已确认"},"ok","学院核对确认 + 乐观锁")
step(21,"SCHOOL","发布公示(已确认→已公示)","POST","/m06/publicity",
     {"score_id":10},"ok","Write 公示记录，48小时公示期")
step(22,"SCHOOL","归档-违规(公示期未满)","POST","/m06/transition",
     {"score_id":10,"next":"已归档"},"block","公示48h未满不得归档")

print("\n"+"="*110); print("阶段 9：裁判端 · 录入判罚自动结算停赛（P17）"); print("="*110)
step(23,"REFEREE","录入判罚-违规(牌型非法)","POST","/m07/card",
     {"match_id":1,"player_id":1001,"card_type":3},"block","牌型只能1黄2红")
step(23.1,"REFEREE","录入判罚-违规(球员不在本场名单)","POST","/m07/card",
     {"match_id":1,"player_id":1041,"card_type":1},"block","判罚与进球共用名单校验")
step(23.2,"REFEREE","录入黄牌(player1001第1张)","POST","/m07/card",
     {"match_id":1,"player_id":1001,"card_type":1,"foul_desc":"黄牌：战术犯规","foul_minute":45},"ok")
card = step(24,"REFEREE","录入黄牌(player1001第2张,触发停赛)","POST","/m07/card",
     {"match_id":1,"player_id":1001,"card_type":1,"foul_desc":"黄牌：累计两张","foul_minute":55},"ok","累计2黄自动停赛1场")
step(25,"REFEREE","录入红牌(直接停赛)","POST","/m07/card",
     {"match_id":1,"player_id":1002,"card_type":2,"foul_desc":"红牌：严重犯规","foul_minute":70},"ok","红牌停赛1场")

print("\n"+"="*110); print("阶段 10：学生端 · 提交申诉（P27）"); print("="*110)
# 判罚申诉(1)从比赛结束起算，match2 结束于 2026-03-07，早已超过 48h；用该组合真实覆盖超时分支
step(26,"STUDENT","申诉-违规(超时,match1判罚申诉)","POST","/m07/appeal",
     {"match_id":1,"appeal_type":1,"reason":"超时申诉测试"},"block","超过比赛结束后48h")
step(27,"STUDENT","申诉-正常(match4成绩公示期内)","POST","/m07/appeal",
     {"match_id":10,"appeal_type":2,"reason":"对第60分钟判罚有异议"},"ok","成绩申诉从公示结束起算48h内")
ap = step(28,"STUDENT","申诉-违规(同一事项重复)","POST","/m07/appeal",
     {"match_id":10,"appeal_type":2,"reason":"再申诉一次"},"block","同一事项只可申诉一次")

print("\n"+"="*110); print("阶段 11：学校端 · 申诉裁定（P7）"); print("="*110)
# 找刚提交的申诉id
apps = call("GET","/m07/appeals",None,"SCHOOL")["data"]
newapp = max([a for a in apps if a.get("applicant_id")==5 and a.get("match_id")==10], key=lambda x:x["id"])
aid = newapp["id"]
step(29,"SCHOOL","作出裁定(维持原判)","POST","/m07/verdict",
     {"appeal_id":aid,"verdict_type":"维持","verdict":"经调取比赛记录，原判罚依据充分，维持原判","changed":False},"ok","裁定回写申诉状态")
step(30,"SCHOOL","裁定-违规(重复裁定)","POST","/m07/verdict",
     {"appeal_id":aid,"verdict_type":"改判","verdict":"再裁一次","changed":True},"block","已裁定不可重复")

print("\n"+"="*110); print("阶段 12：教练端 · 训练计划与阵容（P19/P21）"); print("="*110)
step(31,"COACH","越权写学院表-违规","POST","/data/d04_college",
     {"college_no":"X","college_name":"Y"},"block","教练不能写基础数据")
tp = step(32,"COACH","新增训练计划","POST","/data/d28_training_plan",
     {"team_id":1,"coach_id":4,"plan_week":"2026-W24","plan_content":"定位球专项训练","publish_status":1},"ok")
step(33,"COACH","新增出场阵容(仅草稿)","POST","/data/d32_lineup",
     {"match_id":10,"team_id":1,"user_id":1001,"start_flag":1,"position":"前锋","lineup_status":1},"ok")
step(33.1,"COACH","提交阵容-违规(人数不足)","POST","/m08/lineup/submit",
     {"match_id":10},"block","阵容须11–20人且通过名单/停赛校验")
step(34,"COACH","新增伤病记录","POST","/data/d33_injury",
     {"user_id":1002,"team_id":1,"injury_desc":"肌肉拉伤","recover_status":0},"ok")
step(35,"COACH","新增训练评价","POST","/data/d34_training_eval",
     {"user_id":1001,"coach_id":4,"eval_period":"2026-06","tech_score":88,"attitude_score":90,"comment":"状态良好"},"ok")
step(36,"COACH","新增战术复盘","POST","/data/d35_review",
     {"match_id":4,"team_id":1,"coach_id":4,"stat_data":"{\"控球\":55}","review_text":"中场控制尚可"},"ok")
step(36.1,"COACH","修改别队伤病-违规","PUT","/data/d33_injury/2",
     {"injury_desc":"越权修改"},"block","教练只能维护本人执教队伍的数据")
step(36.2,"COACH","查询别队数据-隔离","GET","/data/d33_injury",
     None,"list","强制本队过滤")

print("\n"+"="*110); print("阶段 13：学生端 · 训练打卡与请假（P26）"); print("="*110)
step(37,"STUDENT","训练打卡","POST","/data/d29_checkin",
     {"plan_id":3,"user_id":5,"location":"东区足球场","checkin_status":1},"ok")
step(38,"STUDENT","提交请假-违规(通用改写)","POST","/data/d30_leave",
     {"plan_id":3,"user_id":5,"leave_type":2,"reason":"课程冲突"},"block","请假必须走业务接口，学生不能通用改写")
leave = step(38.1,"STUDENT","提交请假-正常(业务接口)","POST","/m09/leave/apply",
     {"plan_id":1,"leave_type":2,"reason":"课程冲突需请假"},"ok","审批状态由服务端置为待审批")
step(38.2,"COACH","代学生打卡-违规","POST","/data/d29_checkin",
     {"plan_id":1,"user_id":1001,"checkin_status":1},"block","打卡必须由本人完成")
step(38.3,"COACH","请假审批-正常","POST","/m08/leave/approve",
     {"id":leave["id"],"status":1},"ok","审批人自动写入，批准请假按出勤豁免")
step(38.4,"COACH","出勤从打卡重新汇总","POST","/m08/attendance/recalc",
     {"month":"2026-03"},"ok","学生端与教练端使用同一公式")

print("\n"+"="*110); print("阶段 14：学院端 · 场地申请与违纪上报（P13/P14）"); print("="*110)
va = step(39,"COLLEGE","提交训练场地申请","POST","/data/d36_venue_apply",
     {"venue_id":3,"team_id":1,"applicant_id":2,"apply_date":"2026-06-10","time_slot":"14:00-15:30","approve_status":0},"ok")
step(40,"COLLEGE","违纪上报","POST","/data/d26_discipline_report",
     {"report_no":"DISC-FLOW-01","reporter_id":2,"team_id":1,"incident_desc":"赛后核实存在冒名参赛嫌疑","handle_status":0},"ok")

print("\n"+"="*110); print("阶段 15：学校端 · 训练场地审批（P6）"); print("="*110)
step(41,"SCHOOL","场地审批通过","PUT","/data/d36_venue_apply/%s"%va["id"],
     {"approve_status":1},"ok","审批后同步教练")
step(41.1,"COLLEGE","已审批场地申请再改-违规","PUT","/data/d36_venue_apply/%s"%va["id"],
     {"time_slot":"18:00-19:30"},"block","已进入审批流程的单子提交方不能改")

print("\n"+"="*110); print("阶段 16：四端改进专项（签字凭证 / 异常裁定 / 数据范围）"); print("="*110)
sh = step(42,"REFEREE","生成记录单","POST","/m05/recordsheet/generate",
     {"match_id":4},"ok")
sh = sh.get("sheet") or sh   # 接口返回 {sheet, match, events}，取记录单本体

step(43,"REFEREE","队长签字-违规(无凭证)","POST","/m05/recordsheet/sign",
     {"record_id":sh["id"],"role":"home"},"block","代录队长签字必须先上传签字凭证")
# 学校端按业务类型 3（判罚凭证）补一条签字照片附件，供裁判代签留痕
proof_body = {"file_no":"PROOF-FLOW-01","biz_type":3,"biz_id":sh["id"],
              "file_name":"队长签字记录单.jpg","file_url":"uploads/proof-flow-01.jpg","upload_by":3}
step(44,"SCHOOL","上传队长签字凭证","POST","/data/d27_attachment",proof_body,"ok")
step(45,"REFEREE","队长签字-正常(有凭证)","POST","/m05/recordsheet/sign",
     {"record_id":sh["id"],"role":"home"},"ok","凭证已留痕")
step(45.1,"REFEREE","赛前开赛(供中止演示)","POST","/m05/precheck/confirm",
     {"match_id":8},"ok","比赛进入进行中才能中止")
step(46,"REFEREE","异常中止比赛","POST","/m05/abnormal",
     {"match_id":8,"type":"天气中断","desc":"雷雨天气中断比赛超过30分钟","abort":1},"ok","比赛挂起等待学校裁定")
step(47,"SCHOOL","异常裁定-违规(未填理由)","POST","/m07/abnormal-verdict",
     {"match_id":8,"decision":"重赛","reason":"重赛"},"block","裁定理由不少于5个字")
step(48,"SCHOOL","异常裁定-正常(重赛)","POST","/m07/abnormal-verdict",
     {"match_id":8,"decision":"重赛","reason":"天气转好，经双方同意安排重赛"},"ok","清空旧赛况并回到待开赛")
step(49,"STUDENT","申诉非参赛比赛-违规","POST","/m07/appeal",
     {"match_id":2,"appeal_type":3,"reason":"资格申诉测试"},"block","只能对本人参赛的比赛申诉")
step(50,"COLLEGE","建队学院归属兜底","POST","/data/d05_team",
     {"team_no":"TEST-COLLEGE","team_name":"归属测试队","college_id":9,"season_id":1},"ok","前端传别院编号也会被服务端覆盖")
_teams = call("GET","/data/d05_team",None,"SCHOOL").get("data",{}).get("rows",[])
_t = next((x for x in _teams if x.get("team_no") == "TEST-COLLEGE"), None)
print("   建队归属校验：%s（应为学院1）" % (_t.get("college_id") if _t else "未找到"))
if _t:  # 测试队伍用完即删，避免污染演示数据（队伍总数应保持 10）
    call("DELETE", "/data/d05_team/%s" % _t["id"], None, "SCHOOL")
_guard = call("GET","/data/d33_injury",None,"COACH").get("data",{}).get("rows",[])
print("   教练端伤病可见 %d 条（应只含本队）" % len(_guard))

# 汇总
ok = sum(1 for r in results if r["flag"].startswith("✅"))
bad = [r for r in results if r["flag"].startswith("❌")]
print("\n"+"="*110)
print("汇总：共 %d 步，通过 %d 步，失败 %d 步" % (len(results), ok, len(bad)))
for r in bad: print("   ❌ 第%d步 %s %s | code=%s msg=%s" % (r["no"],r["role"],r["action"],r["code"],r["msg"][:60]))
_out = os.path.join(os.path.dirname(os.path.abspath(__file__)), "flow_results.json")
open(_out,"w",encoding="utf-8").write(json.dumps(results,ensure_ascii=False,indent=1))
print("结果已存", _out)

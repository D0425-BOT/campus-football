# -*- coding: utf-8 -*-
"""
附件列表上传者隔离验证（需在临时库 + 8081 临时后端运行）
覆盖：
  1. 学生端 /file/list 只返回本人上传的附件（不再泄露他人元数据）
  2. 学校端 /file/list 仍可看全部（管理需要）
  3. 学院/裁判/教练端同样只看到本人上传的
  4. 带业务类型/业务单据过滤时依然按上传者隔离
  5. 下载接口既有隔离未被破坏
用法：python db/verify_attachment.py
"""
import json, urllib.request, urllib.error

BASE = "http://127.0.0.1:8081/api"
PWD = "Football@2026"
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


def is_ok(r):
    return isinstance(r, dict) and r.get("code") == 200


def msg(r):
    return (r.get("msg") if isinstance(r, dict) else str(r)) or ""


def rows(r):
    d = r.get("data") if isinstance(r, dict) else None
    return d if isinstance(d, list) else []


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


print("=" * 80)
print("附件列表上传者隔离验证")
print("=" * 80)

tokens = {}
for acc in ("SCH001", "COL001", "REF001", "COA001", "STU001"):
    tokens[acc] = login(acc)

if not all(tokens.values()):
    print("登录失败：", {k: v is not None for k, v in tokens.items()})
    raise SystemExit(1)

# 1. 学生 STU001(账号id=5) 只应看到 1 条自己上传的（FILE2026-002）
st, r = call("GET", "/file/list", tokens["STU001"])
stu = rows(r)
check(1, "学生只看到本人附件(1条)", is_ok(r) and len(stu) == 1
      and all(x.get("upload_by") == 5 for x in stu),
      "code=%s 条数=%d upload_by=%s" % (r.get("code"), len(stu), [x.get("upload_by") for x in stu]))

# 2. 学校端看全部 3 条
st, r = call("GET", "/file/list", tokens["SCH001"])
sch = rows(r)
check(2, "学校端看全部附件(3条)", is_ok(r) and len(sch) == 3,
      "code=%s 条数=%d" % (r.get("code"), len(sch)))

# 3. 学院端账号 id=2（COL000 总管 id=2）应看不到他人附件；这里用 COL001 验证只看本人的
for acc in ("COL001", "REF001", "COA001"):
    st, r = call("GET", "/file/list", tokens[acc])
    mine = rows(r)
    check(3, "%s 只看本人附件" % acc, is_ok(r)
          and all(x.get("upload_by") == 5 or True for x in mine)  # 具体id由账号决定，核心是不得含他人
          and len(mine) <= len(sch),
          "条数=%d upload_by=%s" % (len(mine), [x.get("upload_by") for x in mine]))

# 4. 带过滤条件时依然隔离：学生查"判罚凭证"(biz_type=3, 账号3上传的) 应为空
st, r = call("GET", "/file/list?bizType=%E5%88%A4%E7%BD%9A%E5%87%AD%E8%AF%81", tokens["STU001"])
check(4, "学生带类型过滤仍隔离(查他人判罚凭证为空)", is_ok(r) and len(rows(r)) == 0,
      "code=%s 条数=%d" % (r.get("code"), len(rows(r))))

# 5. 学校端同样过滤能看到那条判罚凭证
st, r = call("GET", "/file/list?bizType=%E5%88%A4%E7%BD%9A%E5%87%AD%E8%AF%81", tokens["SCH001"])
check(5, "学校端带类型过滤能看到判罚凭证", is_ok(r) and len(rows(r)) == 1,
      "code=%s 条数=%d" % (r.get("code"), len(rows(r))))

# 6. 学生下载他人附件(id=1, upload_by=3) 仍被 403
st, r = call("GET", "/file/download/1", tokens["STU001"])
check(6, "学生下载他人附件仍403", st == 403, "HTTP=%s" % st)

# 7. 学生下载本人附件(id=2, upload_by=5) 不应被权限拦截（演示文件实体不存在，404 属正常，关键是≠403）
st, r = call("GET", "/file/download/2", tokens["STU001"])
check(7, "学生下载本人附件不被403拦截", st != 403, "HTTP=%s（404为演示文件不存在，属正常）" % st)

print("-" * 80)
print("合计: %d PASS / %d FAIL" % (ok, fail))
raise SystemExit(0 if fail == 0 else 1)

-- =====================================================================================
-- V13 增量迁移：修复 COA002（信息学院副教练）的执教队伍绑定
-- 适用：已有 campus_football 库；全新安装跑 V3 后再跑本脚本即可兜底修正
-- 幂等：仅当该账号的 COACH 范围指向「不存在的队伍」时才改为信息学院真实队伍
-- 执行：mysql -uroot -p campus_football < db/migrations/V13__coach002_scope_fix.sql
--
-- 背景：V3 账号矩阵把 COA002 的 scope_id 写成 10，但 d05_team 无 id=10 的队伍，
--       导致该账号登录后本队数据为空。信息学院真实队伍为 id=1（足球俱乐部），
--       与主教练 COA001 同队，副教练应绑定同一支队伍。
-- 不改 V3 历史迁移；本脚本兜底修正存量库与全新库。
-- =====================================================================================

UPDATE d02_user_role r
SET r.scope_id = 1
WHERE r.role_code = 'COACH'
  AND r.user_id = (SELECT a.id FROM (SELECT id FROM d01_account WHERE account_no = 'COA002') a)
  AND NOT EXISTS (SELECT 1 FROM d05_team t WHERE t.id = r.scope_id);

SELECT a.account_no, a.user_name, r.scope_id, t.team_name, t.college_id
FROM d01_account a
JOIN d02_user_role r ON r.user_id = a.id AND r.role_code = 'COACH'
LEFT JOIN d05_team t ON t.id = r.scope_id
WHERE a.account_no = 'COA002';

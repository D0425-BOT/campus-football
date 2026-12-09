-- =====================================================================================
-- V11 增量迁移：修复两级发布历史消息 biz_id 回填遗漏
-- 适用：已有 campus_football 库；幂等可重复执行
-- 执行：mysql -uroot -p campus_football < db/migrations/V11__message_backfill_fix.sql
--
-- 问题背景：
--   V10 用半角冒号（'赛事待转发:' / '赛事报名:'）匹配标题回填 biz_id，
--   但系统实际生成的标题用的是全角冒号（'赛事待转发：' / '赛事报名：' / '赛事开放报名：'），
--   一个字之差导致回填全部落空：赛事 9 的 10 条消息 biz_id 全为 NULL，
--   删除/撤销赛事时 deleteEventFlowMessages 按 biz_id 清理自然清不掉。
--   此外 sample_data.sql 两级消息种子原本也未写 biz_type/biz_id（已在源头修正）。
--
-- 修复：宽松匹配三类标题（全角/半角冒号通吃），按最长赛事名关联避免子串误匹配，
--      biz_type 7=待学院转发（含「待转发」「开放报名」）、8=待教练报名（「赛事报名：」）。
-- 不新增数据表，D1—D40 不变。
-- =====================================================================================

SET NAMES utf8mb4;

-- 历史两级发布消息回填：只处理 biz_id 为空、标题以「赛事待转发 / 赛事开放报名 / 赛事报名」开头的系统消息
UPDATE `d37_message` m
JOIN `d10_event` e ON e.id = (
    SELECT e2.id FROM `d10_event` e2
    WHERE m.title LIKE CONCAT('%', e2.event_name, '%')
    ORDER BY CHAR_LENGTH(e2.event_name) DESC, e2.id ASC
    LIMIT 1
)
SET m.biz_id = e.id,
    m.biz_type = CASE
        WHEN m.title LIKE '%赛事报名%' AND m.title NOT LIKE '%开放报名%' THEN 8
        ELSE 7
    END
WHERE m.biz_id IS NULL
  AND (m.title LIKE '赛事待转发%' OR m.title LIKE '赛事开放报名%' OR m.title LIKE '赛事报名%');

-- 孤儿消息兜底：赛事已被删除（d10_event 无此 id），标题赛事名匹配不上，
-- 但 msg_no 形如 EVTM{eventId}-{adminId}，从前缀提取 event_id 回填 biz_id=7，
-- 供下面「指向不存在赛事」的清理步骤一并删除。否则这些消息 biz_id 永远为 NULL，
-- 既清不掉又会一直挂在学院管理员的消息列表里。
UPDATE `d37_message` m
SET m.biz_id = CAST(SUBSTRING_INDEX(SUBSTRING(m.msg_no, 5), '-', 1) AS UNSIGNED),
    m.biz_type = 7
WHERE m.biz_id IS NULL AND m.msg_no REGEXP '^EVTM[0-9]+-';

-- 清理指向不存在赛事的两级待办与消息（ biz_id 已回填，这里能准确识别）
DELETE t FROM `d38_todo` t
LEFT JOIN `d10_event` e ON e.id = t.biz_id
WHERE t.biz_type IN (7, 8) AND t.biz_id IS NOT NULL AND e.id IS NULL;

DELETE m FROM `d37_message` m
LEFT JOIN `d10_event` e ON e.id = m.biz_id
WHERE m.biz_type IN (7, 8) AND m.biz_id IS NOT NULL AND e.id IS NULL;

SELECT 'V11 完成' AS item,
       (SELECT COUNT(*) FROM d37_message WHERE biz_type IN (7,8) AND biz_id IS NOT NULL) AS linked_msgs,
       (SELECT COUNT(*) FROM d37_message WHERE biz_id IS NULL
          AND (title LIKE '赛事待转发%' OR title LIKE '赛事开放报名%' OR title LIKE '赛事报名%')) AS still_unlinked;

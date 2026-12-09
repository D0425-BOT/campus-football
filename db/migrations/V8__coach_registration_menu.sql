-- =====================================================================================
-- V8 增量迁移：报名环节移交主教练（学生自助报名 → 教练代报名）
-- 适用：已有 campus_football 库；幂等可重复执行
-- 执行：mysql -uroot -p campus_football < db/migrations/V8__coach_registration_menu.sql
--
-- 说明：
--   - 报名菜单 M03_REGISTER 从学生端移交给教练端；学院端保留（初审仍由学院办理），学校端保留（审批）。
--   - 具体按钮权限（qual.apply/roster.add/reg.submit → COACH）由后端 Perm.java 与前端 perm.js 控制，
--     不依赖本表的 api_path 精度，本表只管菜单可见性。
--   - 不新增数据表、不改账号，D1—D40 不变。
-- =====================================================================================

SET NAMES utf8mb4;

-- 1) 学生端不再显示报名菜单
DELETE FROM d03_permission WHERE role_code = 'STUDENT' AND menu_code = 'M03_REGISTER';

-- 2) 教练端新增报名菜单（若不存在）
INSERT INTO d03_permission (`role_id`, `role_code`, `menu_code`, `api_path`, `perm_type`)
SELECT 4, 'COACH', 'M03_REGISTER', '/api/m03/apply', 1
WHERE NOT EXISTS (
  SELECT 1 FROM d03_permission WHERE role_code = 'COACH' AND menu_code = 'M03_REGISTER'
);

-- 3) 确认结果
SELECT role_code, menu_code, api_path FROM d03_permission WHERE menu_code = 'M03_REGISTER' ORDER BY role_code;

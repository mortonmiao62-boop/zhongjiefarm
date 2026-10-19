-- 增量迁移：活动表增加结束时间（已存在数据库时执行）
USE zhongjie_farm;

ALTER TABLE activity ADD COLUMN end_time DATETIME NULL;
UPDATE activity SET end_time = DATE_ADD(activity_time, INTERVAL 4 HOUR) WHERE end_time IS NULL;

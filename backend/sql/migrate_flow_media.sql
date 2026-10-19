-- 农事服务流程 + 活动影像墙 增量脚本（已有数据库时执行，不重建库）
USE zhongjie_farm;

CREATE TABLE IF NOT EXISTS service_flow(
  flow_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  order_id BIGINT NOT NULL,
  step_name VARCHAR(50) NOT NULL,
  flow_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  description VARCHAR(300),
  image VARCHAR(300),
  video VARCHAR(300),
  operator VARCHAR(50),
  INDEX idx_oid(order_id)
)ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS activity_media(
  media_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  activity_id BIGINT NOT NULL,
  media_type TINYINT DEFAULT 0,
  media_url VARCHAR(300) NOT NULL,
  caption VARCHAR(200),
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_aid(activity_id)
)ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 演示数据（按需执行；重复执行会重复插入，已插入过可跳过）
INSERT INTO service_flow(order_id,step_name,flow_time,description,image,video,operator) VALUES
(2,'接单确认',NOW()-INTERVAL 1 DAY,'管理员已接单，安排农技员现场处置',NULL,NULL,'管理员'),
(2,'出发',NOW()-INTERVAL 22 HOUR,'农技员携带药剂与工具出发',NULL,NULL,'王师傅'),
(2,'到达地块',NOW()-INTERVAL 20 HOUR,'到达 LP-WF-005 地块，核实虫情','/uploads/0026c04e_冬小麦.jpg',NULL,'王师傅'),
(2,'作业中',NOW()-INTERVAL 16 HOUR,'喷洒低毒生物药剂，重点防治蚜虫','/uploads/0026c04e_冬小麦.jpg',NULL,'王师傅');

INSERT INTO activity_media(activity_id,media_type,media_url,caption) VALUES
(1,0,'/uploads/0026c04e_冬小麦.jpg','基地冬小麦田'),
(1,0,'/uploads/f64cecb0_夏玉米.jpg','玉米丰收景象'),
(2,0,'/uploads/11bf59ab_壤土.jpeg','亲子体验地块');

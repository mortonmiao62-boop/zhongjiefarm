DROP DATABASE IF EXISTS zhongjie_farm;
CREATE DATABASE zhongjie_farm DEFAULT CHARSET utf8mb4;
USE zhongjie_farm;

CREATE TABLE admin_info(admin_id BIGINT AUTO_INCREMENT PRIMARY KEY,admin_name VARCHAR(50) NOT NULL,login_account VARCHAR(50) NOT NULL UNIQUE,login_pass VARCHAR(128) NOT NULL,role_flag TINYINT DEFAULT 1,last_login DATETIME,create_time DATETIME DEFAULT CURRENT_TIMESTAMP)ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE crop_type(crop_id BIGINT AUTO_INCREMENT PRIMARY KEY,crop_name VARCHAR(50) NOT NULL,temp_min DECIMAL(5,2) NOT NULL,temp_max DECIMAL(5,2) NOT NULL,humidity_min DECIMAL(5,2) NOT NULL,humidity_max DECIMAL(5,2) NOT NULL,light_min INT DEFAULT 0,light_max INT DEFAULT 120000,growth_days INT NOT NULL,drought_threshold DECIMAL(5,2),flood_threshold DECIMAL(6,2),crop_desc VARCHAR(200),crop_image VARCHAR(300),create_time DATETIME DEFAULT CURRENT_TIMESTAMP)ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE farmer_user(farmer_id BIGINT AUTO_INCREMENT PRIMARY KEY,farmer_name VARCHAR(50) NOT NULL,phone VARCHAR(20) NOT NULL UNIQUE,login_code VARCHAR(10),login_pass VARCHAR(100) DEFAULT '$2a$10$R6Ovhypv3rb204Qz2cs7seFXY2WEje/kquXIxYhs/mSYkJJI/sU6q',village VARCHAR(100),plot_count TINYINT DEFAULT 0,farmer_status TINYINT DEFAULT 1,create_time DATETIME DEFAULT CURRENT_TIMESTAMP)ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE land_plot(plot_id BIGINT AUTO_INCREMENT PRIMARY KEY,plot_code VARCHAR(50) NOT NULL,plot_area DECIMAL(10,2) NOT NULL,farmer_id BIGINT DEFAULT 0,crop_id BIGINT,plot_lng DECIMAL(10,6),plot_lat DECIMAL(10,6),soil_type VARCHAR(20),plot_image VARCHAR(300),plot_status TINYINT DEFAULT 1,create_time DATETIME DEFAULT CURRENT_TIMESTAMP,INDEX idx_fid(farmer_id),UNIQUE KEY uk_plot_owner_name(farmer_id,plot_code))ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE sim_weather(weather_id BIGINT AUTO_INCREMENT PRIMARY KEY,plot_id BIGINT NOT NULL,sim_time DATETIME NOT NULL,temperature DECIMAL(5,2) NULL,humidity DECIMAL(5,2) NULL,light_val INT NULL,rainfall DECIMAL(6,2) DEFAULT NULL,data_source VARCHAR(32) DEFAULT 'legacy_unknown',source_info TEXT NULL,warn_level TINYINT DEFAULT 0,create_time DATETIME DEFAULT CURRENT_TIMESTAMP,INDEX idx_pt(plot_id,sim_time))ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE warn_record(warn_id BIGINT AUTO_INCREMENT PRIMARY KEY,plot_id BIGINT NOT NULL,crop_id BIGINT,weather_id BIGINT,warn_kind VARCHAR(30) NOT NULL,trigger_val DECIMAL(6,2),real_val DECIMAL(6,2),warn_grade TINYINT DEFAULT 1,deal_flag TINYINT DEFAULT 0,farmer_ack TINYINT DEFAULT 0,deal_time DATETIME,deal_remark VARCHAR(200),create_time DATETIME DEFAULT CURRENT_TIMESTAMP)ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE adopt_request(request_id BIGINT AUTO_INCREMENT PRIMARY KEY,farmer_id BIGINT NOT NULL,plot_id BIGINT NOT NULL,crop_id BIGINT NOT NULL,req_status TINYINT DEFAULT 0,req_time DATETIME DEFAULT CURRENT_TIMESTAMP,deal_time DATETIME,deal_remark VARCHAR(200))ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE service_order(order_id BIGINT AUTO_INCREMENT PRIMARY KEY,plot_id BIGINT NOT NULL,farmer_id BIGINT NOT NULL,crop_id BIGINT,service_type VARCHAR(20) NOT NULL,order_status TINYINT DEFAULT 0,remark VARCHAR(200),create_time DATETIME DEFAULT CURRENT_TIMESTAMP,deal_time DATETIME,deal_remark VARCHAR(200),INDEX idx_fid(farmer_id),INDEX idx_status(order_status))ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE service_flow(flow_id BIGINT AUTO_INCREMENT PRIMARY KEY,order_id BIGINT NOT NULL,step_name VARCHAR(50) NOT NULL,flow_time DATETIME DEFAULT CURRENT_TIMESTAMP,description VARCHAR(300),image VARCHAR(300),video VARCHAR(300),operator VARCHAR(50),INDEX idx_oid(order_id))ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE growth_record(record_id BIGINT AUTO_INCREMENT PRIMARY KEY,plot_id BIGINT NOT NULL,crop_id BIGINT,stage VARCHAR(20) NOT NULL,record_time DATETIME NOT NULL,description TEXT,image VARCHAR(300),operator VARCHAR(50),create_time DATETIME DEFAULT CURRENT_TIMESTAMP,INDEX idx_plot(plot_id))ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE activity(activity_id BIGINT AUTO_INCREMENT PRIMARY KEY,title VARCHAR(100) NOT NULL,content VARCHAR(500),activity_time DATETIME,end_time DATETIME,location VARCHAR(100),capacity INT DEFAULT 0,signup_count INT DEFAULT 0,activity_status TINYINT DEFAULT 0,cover_image VARCHAR(300),create_time DATETIME DEFAULT CURRENT_TIMESTAMP)ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE activity_signup(signup_id BIGINT AUTO_INCREMENT PRIMARY KEY,activity_id BIGINT NOT NULL,farmer_id BIGINT NOT NULL,signup_time DATETIME DEFAULT CURRENT_TIMESTAMP,signup_status TINYINT DEFAULT 0,UNIQUE KEY uk_act_farmer(activity_id,farmer_id),INDEX idx_fid(farmer_id),UNIQUE KEY uk_plot_owner_name(farmer_id,plot_code))ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE activity_media(media_id BIGINT AUTO_INCREMENT PRIMARY KEY,activity_id BIGINT NOT NULL,media_type TINYINT DEFAULT 0,media_url VARCHAR(300) NOT NULL,caption VARCHAR(200),create_time DATETIME DEFAULT CURRENT_TIMESTAMP,INDEX idx_aid(activity_id))ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE plant_plan(plan_id BIGINT AUTO_INCREMENT PRIMARY KEY,plot_id BIGINT NOT NULL,crop_id BIGINT,quality_flag TINYINT DEFAULT 0,public_flag TINYINT DEFAULT 0,plan_title VARCHAR(200) NOT NULL,plan_content TEXT,create_time DATETIME DEFAULT CURRENT_TIMESTAMP,INDEX idx_plot(plot_id))ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE article(article_id BIGINT AUTO_INCREMENT PRIMARY KEY,title VARCHAR(100) NOT NULL,content TEXT,cover_image VARCHAR(300),create_time DATETIME DEFAULT CURRENT_TIMESTAMP)ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO admin_info VALUES(1,'系统管理员','admin','$2a$10$yeic/z3kAPupuA3dzgzDsejX7FzPLNph2j1N1pgNT3clP4jpOJIsq',1,NULL,NOW());

-- 作物数据（图用 Unsplash 搜索，关键词对应用作物名）
INSERT INTO crop_type VALUES
(1,'冬小麦',5,25,40,80,5000,80000,230,2,45,'华北主粮，秋播夏收','/uploads/0026c04e_冬小麦.jpg',NOW()),
(2,'夏玉米',18,32,50,85,8000,100000,110,5,60,'夏季高产作物','/uploads/f64cecb0_夏玉米.jpg',NOW()),
(3,'黄瓜',15,30,60,90,6000,70000,90,3,40,'设施蔬菜','/uploads/201abdb9_黄瓜.jpg',NOW()),
(4,'番茄',15,28,45,75,8000,90000,120,3,50,'茄科喜光','/uploads/aeaac812_番茄.jpg',NOW()),
(5,'水稻',20,35,60,90,10000,100000,150,5,70,'主要粮食作物','/uploads/d3f4b500_水稻.jpg',NOW()),
(6,'大豆',18,30,50,80,6000,80000,100,4,55,'豆科固氮作物','/uploads/bc59748f_大豆.jpg',NOW()),
(7,'棉花',20,33,45,75,15000,100000,160,5,50,'经济作物','/uploads/024f5462_棉花.jpg',NOW()),
(8,'花生',20,30,50,75,8000,90000,130,3,60,'油料作物','/uploads/0a03d4d5_花生.jpg',NOW()),
(9,'马铃薯',10,23,55,85,5000,60000,90,3,50,'耐寒块茎作物','/uploads/f5cd3a0e_马铃薯.jpg',NOW()),
(10,'辣椒',18,30,50,80,8000,85000,120,3,45,'茄科蔬菜','/uploads/74ef4bb1_辣椒.jpg',NOW()),
(11,'茄子',20,30,55,85,7000,80000,110,4,50,'茄科蔬菜','/uploads/cb71a8e2_茄子.png',NOW()),
(12,'大白菜',10,22,60,85,4000,50000,80,3,40,'秋冬蔬菜','/uploads/26a9955c_白菜.png',NOW()),
(13,'胡萝卜',15,25,50,80,5000,60000,100,3,40,'根茎蔬菜','/uploads/841da9d7_胡萝卜.png',NOW()),
(14,'大蒜',5,22,45,75,5000,60000,180,2,35,'葱属耐寒作物','/uploads/7454fe37_大蒜.png',NOW()),
(15,'草莓',15,25,50,80,6000,70000,180,3,35,'大棚冬春栽培','/uploads/4b815747_草莓.png',NOW()),
(16,'葡萄',15,30,45,75,10000,90000,200,4,50,'藤本水果','/uploads/e0a1c350_葡萄.png',NOW());

INSERT INTO farmer_user VALUES(1,'彭于晏','15805374457',NULL,'$2a$10$R6Ovhypv3rb204Qz2cs7seFXY2WEje/kquXIxYhs/mSYkJJI/sU6q','潍坊市寒亭区高里街道',5,1,NOW());

-- 地块（图用 Unsplash 农田关键词）
INSERT INTO land_plot VALUES
(1,'LP-WF-001',3.50,1,1,119.102,36.712,'壤土','/uploads/11bf59ab_壤土.jpeg',1,NOW()),
(2,'LP-WF-002',2.80,1,2,119.116,36.723,'沙土','/uploads/d039fc5e_沙土.jpg',1,NOW()),
(3,'LP-WF-003',1.50,1,3,119.092,36.709,'黏土','/uploads/8bd0cb4e_黏土.jpeg',1,NOW()),
(4,'LP-WF-004',4.20,1,4,119.128,36.736,'壤土','/uploads/11bf59ab_壤土.jpeg',1,NOW()),
(5,'LP-WF-005',2.00,1,1,119.088,36.719,'黑土','/uploads/b7aed052_黑土.jpeg',1,NOW()),
(6,'LP-IDLE-001',2.50,0,NULL,119.105,36.715,'壤土','/uploads/11bf59ab_壤土.jpeg',0,NOW()),
(7,'LP-IDLE-002',1.80,0,NULL,119.098,36.722,'沙土','/uploads/d039fc5e_沙土.jpg',0,NOW()),
(8,'LP-IDLE-003',3.00,0,NULL,119.112,36.708,'黑土','/uploads/b7aed052_黑土.jpeg',0,NOW());

SET @d=DATE_SUB(NOW(),INTERVAL 7 DAY);
INSERT INTO sim_weather(plot_id,sim_time,temperature,humidity,light_val,rainfall)VALUES
(1,DATE_ADD(@d,INTERVAL 0 HOUR),23.5,82,0,0),(1,DATE_ADD(@d,INTERVAL 3 HOUR),22.8,85,0,0),(1,DATE_ADD(@d,INTERVAL 6 HOUR),25.2,78,38000,0),(1,DATE_ADD(@d,INTERVAL 9 HOUR),28.6,65,72000,0),(1,DATE_ADD(@d,INTERVAL 12 HOUR),31.2,55,90000,0),(1,DATE_ADD(@d,INTERVAL 15 HOUR),30.8,58,65000,3.5),(1,DATE_ADD(@d,INTERVAL 18 HOUR),27.5,68,12000,0),(1,DATE_ADD(@d,INTERVAL 21 HOUR),25.0,75,0,0),(1,DATE_ADD(@d,INTERVAL 24 HOUR),23.2,83,0,0),(1,DATE_ADD(@d,INTERVAL 27 HOUR),24.8,80,42000,0),(1,DATE_ADD(@d,INTERVAL 30 HOUR),29.0,63,75000,0),(1,DATE_ADD(@d,INTERVAL 33 HOUR),32.0,52,92000,0),(1,DATE_ADD(@d,INTERVAL 36 HOUR),31.5,56,68000,8.2),(1,DATE_ADD(@d,INTERVAL 39 HOUR),28.0,66,15000,0),(1,DATE_ADD(@d,INTERVAL 42 HOUR),26.2,72,0,0),(1,DATE_ADD(@d,INTERVAL 45 HOUR),24.5,78,0,0),(1,DATE_ADD(@d,INTERVAL 48 HOUR),23.0,80,0,0),(1,DATE_ADD(@d,INTERVAL 51 HOUR),26.0,71,40000,0),(1,DATE_ADD(@d,INTERVAL 54 HOUR),29.5,60,78000,0),(1,DATE_ADD(@d,INTERVAL 57 HOUR),33.0,48,95000,0),(1,DATE_ADD(@d,INTERVAL 60 HOUR),32.5,50,70000,0),(1,DATE_ADD(@d,INTERVAL 63 HOUR),29.0,62,14000,0),(1,DATE_ADD(@d,INTERVAL 66 HOUR),26.5,70,0,0),(1,DATE_ADD(@d,INTERVAL 69 HOUR),24.8,77,0,0),(1,DATE_ADD(@d,INTERVAL 72 HOUR),23.8,81,0,0),(1,DATE_ADD(@d,INTERVAL 75 HOUR),25.5,74,41000,0),(1,DATE_ADD(@d,INTERVAL 78 HOUR),28.5,64,76000,0),(1,DATE_ADD(@d,INTERVAL 81 HOUR),31.0,54,91000,12.5),(1,DATE_ADD(@d,INTERVAL 84 HOUR),30.5,57,67000,1.0),(1,DATE_ADD(@d,INTERVAL 87 HOUR),27.8,66,13000,0),(1,DATE_ADD(@d,INTERVAL 90 HOUR),26.0,73,0,0),(1,DATE_ADD(@d,INTERVAL 93 HOUR),24.2,79,0,0),(1,DATE_ADD(@d,INTERVAL 96 HOUR),24.0,82,0,0),(1,DATE_ADD(@d,INTERVAL 99 HOUR),26.5,72,43000,0),(1,DATE_ADD(@d,INTERVAL 102 HOUR),29.0,61,77000,0),(1,DATE_ADD(@d,INTERVAL 105 HOUR),32.5,50,94000,0),(1,DATE_ADD(@d,INTERVAL 108 HOUR),31.8,53,69000,6.0),(1,DATE_ADD(@d,INTERVAL 111 HOUR),28.5,63,15000,0),(1,DATE_ADD(@d,INTERVAL 114 HOUR),26.8,71,0,0),(1,DATE_ADD(@d,INTERVAL 117 HOUR),25.0,76,0,0),(1,DATE_ADD(@d,INTERVAL 120 HOUR),23.5,80,0,0),(1,DATE_ADD(@d,INTERVAL 123 HOUR),25.8,73,40000,0),(1,DATE_ADD(@d,INTERVAL 126 HOUR),29.2,59,78000,0),(1,DATE_ADD(@d,INTERVAL 129 HOUR),33.5,46,96000,0),(1,DATE_ADD(@d,INTERVAL 132 HOUR),31.0,51,72000,0),(1,DATE_ADD(@d,INTERVAL 135 HOUR),28.0,64,16000,0),(1,DATE_ADD(@d,INTERVAL 138 HOUR),26.5,69,0,0),(1,DATE_ADD(@d,INTERVAL 141 HOUR),24.5,75,0,0),(1,DATE_ADD(@d,INTERVAL 144 HOUR),23.0,83,0,0),(1,DATE_ADD(@d,INTERVAL 147 HOUR),25.0,75,38000,0),(1,DATE_ADD(@d,INTERVAL 150 HOUR),28.8,62,75000,0),(1,DATE_ADD(@d,INTERVAL 153 HOUR),31.5,53,88000,15.0),(1,DATE_ADD(@d,INTERVAL 156 HOUR),30.2,56,64000,2.0),(1,DATE_ADD(@d,INTERVAL 159 HOUR),27.5,67,11000,0),(1,DATE_ADD(@d,INTERVAL 162 HOUR),25.8,72,0,0),(1,DATE_ADD(@d,INTERVAL 165 HOUR),24.0,78,0,0);
INSERT INTO sim_weather(plot_id,sim_time,temperature,humidity,light_val,rainfall)SELECT 2,sim_time,ROUND(temperature+0.6,2),ROUND(humidity-2.5,2),light_val+1800,ROUND(rainfall*0.9,2)FROM sim_weather WHERE plot_id=1;
INSERT INTO sim_weather(plot_id,sim_time,temperature,humidity,light_val,rainfall)SELECT 3,sim_time,ROUND(temperature-0.7,2),ROUND(humidity+2.8,2),light_val-1200,ROUND(rainfall*1.1,2)FROM sim_weather WHERE plot_id=1;
INSERT INTO sim_weather(plot_id,sim_time,temperature,humidity,light_val,rainfall)SELECT 4,sim_time,ROUND(temperature+1.1,2),ROUND(humidity-1.8,2),light_val+900,ROUND(rainfall*0.75,2)FROM sim_weather WHERE plot_id=1;
INSERT INTO sim_weather(plot_id,sim_time,temperature,humidity,light_val,rainfall)SELECT 5,sim_time,ROUND(temperature-0.4,2),ROUND(humidity+1.5,2),light_val-600,ROUND(rainfall*1.15,2)FROM sim_weather WHERE plot_id=1;
INSERT INTO warn_record(plot_id,crop_id,weather_id,warn_kind,trigger_val,real_val,warn_grade)SELECT sw.plot_id,lp.crop_id,sw.weather_id,'高温',35.0,sw.temperature,1 FROM sim_weather sw JOIN land_plot lp ON sw.plot_id=lp.plot_id WHERE sw.temperature>35;
INSERT INTO warn_record(plot_id,crop_id,weather_id,warn_kind,trigger_val,real_val,warn_grade)SELECT sw.plot_id,lp.crop_id,sw.weather_id,'高湿',90.0,sw.humidity,1 FROM sim_weather sw JOIN land_plot lp ON sw.plot_id=lp.plot_id WHERE sw.humidity>90;

-- 溯源记录（成长采摘全流程演示数据）
INSERT INTO growth_record(plot_id,crop_id,stage,record_time,description,operator,image) VALUES
(1,1,'播种',NOW()-INTERVAL 200 DAY,'精选冬小麦良种，机械化精量播种','管理员',NULL),
(1,1,'出苗',NOW()-INTERVAL 190 DAY,'出苗整齐，苗情良好','管理员',NULL),
(1,1,'生长',NOW()-INTERVAL 150 DAY,'完成冬前追肥与灌溉','管理员',NULL),
(1,1,'开花',NOW()-INTERVAL 90 DAY,'进入抽穗扬花期，光照充足','管理员',NULL),
(1,1,'结果',NOW()-INTERVAL 40 DAY,'灌浆期，籽粒饱满','管理员','/uploads/0026c04e_冬小麦.jpg'),
(1,1,'成熟',NOW()-INTERVAL 10 DAY,'腊熟末期，待收获','管理员','/uploads/0026c04e_冬小麦.jpg'),
(2,2,'播种',NOW()-INTERVAL 90 DAY,'夏玉米免耕播种','管理员',NULL),
(2,2,'出苗',NOW()-INTERVAL 82 DAY,'出苗率达到95%','管理员',NULL),
(2,2,'生长',NOW()-INTERVAL 50 DAY,'拔节期追施氮肥','管理员',NULL),
(2,2,'开花',NOW()-INTERVAL 20 DAY,'抽雄吐丝期','管理员',NULL),
(2,2,'结果',NOW()-INTERVAL 8 DAY,'果穗灌浆','管理员','/uploads/f64cecb0_夏玉米.jpg'),
(3,3,'播种',NOW()-INTERVAL 60 DAY,'黄瓜育苗移栽定植','管理员',NULL),
(3,3,'出苗',NOW()-INTERVAL 53 DAY,'缓苗成功，长势旺盛','管理员',NULL),
(3,3,'生长',NOW()-INTERVAL 30 DAY,'搭架引蔓，开始整枝','管理员',NULL),
(3,3,'开花',NOW()-INTERVAL 12 DAY,'进入开花坐果期','管理员',NULL),
(3,3,'结果',NOW()-INTERVAL 5 DAY,'头茬黄瓜进入采收期','管理员','/uploads/201abdb9_黄瓜.jpg');

-- 线下活动（线上报名·线下参与演示数据）
INSERT INTO activity(title,content,activity_time,end_time,location,capacity,signup_count,activity_status,cover_image) VALUES
('秋日采摘节','现场体验采摘冬小麦、玉米，参观数字农田基地，含午餐与农事讲解',NOW()+INTERVAL 6 DAY,NOW()+INTERVAL 6 DAY+INTERVAL 4 HOUR,'种界农场基地',30,0,0,'/uploads/0026c04e_冬小麦.jpg'),
('亲子农耕体验营','认养地块除草、浇水、采摘，培养孩子劳动意识',NOW()+INTERVAL 13 DAY,NOW()+INTERVAL 13 DAY+INTERVAL 4 HOUR,'种界农场基地',20,0,0,'/uploads/11bf59ab_壤土.jpeg');

-- 活动影像墙（演示数据）
INSERT INTO activity_media(activity_id,media_type,media_url,caption) VALUES
(1,0,'/uploads/0026c04e_冬小麦.jpg','基地冬小麦田'),
(1,0,'/uploads/f64cecb0_夏玉米.jpg','玉米丰收景象'),
(2,0,'/uploads/11bf59ab_壤土.jpeg','亲子体验地块');

-- 农事工单（演示数据）
INSERT INTO service_order(plot_id,farmer_id,crop_id,service_type,order_status,remark,create_time) VALUES
(4,1,4,'浇水',0,'近期天气干燥，请及时浇水',NOW()-INTERVAL 1 DAY),
(5,1,1,'驱虫',1,'发现蚜虫，请安排防治',NOW()-INTERVAL 2 DAY);

-- 工单服务流程（演示数据，对应上面"驱虫"工单）
INSERT INTO service_flow(order_id,step_name,flow_time,description,image,video,operator) VALUES
(2,'接单确认',NOW()-INTERVAL 1 DAY,'管理员已接单，安排农技员现场处置',NULL,NULL,'管理员'),
(2,'出发',NOW()-INTERVAL 22 HOUR,'农技员携带药剂与工具出发',NULL,NULL,'王师傅'),
(2,'到达地块',NOW()-INTERVAL 20 HOUR,'到达 LP-WF-005 地块，核实虫情','/uploads/0026c04e_冬小麦.jpg',NULL,'王师傅'),
(2,'作业中',NOW()-INTERVAL 16 HOUR,'喷洒低毒生物药剂，重点防治蚜虫','/uploads/0026c04e_冬小麦.jpg',NULL,'王师傅');

-- AI 智能种植方案（演示数据，标记优良批次）
INSERT INTO plant_plan(plot_id,crop_id,quality_flag,public_flag,plan_title,plan_content) VALUES
(1,1,1,1,'冬小麦·最优可复用种植方案','【冬小麦】最优可复用种植方案
地块：LP-WF-001｜面积：3.50 亩｜土壤：壤土
生长周期：约 230 天｜适宜温度 5~25℃｜适宜湿度 40~80%
品质评级：⭐⭐⭐ 优良批次（标杆方案）
──────────────────────────
一、生育期安排（基于真实农事记录）
  1. 🌰 播种（约200天前）：精选冬小麦良种，机械化精量播种
  2. 🌱 出苗（约190天前）：出苗整齐，苗情良好
  3. 🌿 生长（约150天前）：完成冬前追肥与灌溉
  4. 🌸 开花（约90天前）：进入抽穗扬花期，光照充足
  5. 🍅 结果（约40天前）：灌浆期，籽粒饱满
  6. 🌾 成熟（约10天前）：腊熟末期，待收获
二、环境管理
  · 温度：5~25℃
  · 湿度：40~80%
  · 光照：5000~80000 lux
三、水肥管理要点
  · 生长：完成冬前追肥与灌溉
  · 干旱阈值 2mm、洪涝阈值 45mm，据此调控水分。
四、病虫害防治
  · 定期巡查，发现病虫害及时绿色防控。
五、采收与品质标准
  · 本批次已标记【品质优良】，作为可复用标杆方案推荐。
  · 严格按成熟标准采收，采后及时保鲜储运，保持品质。');

-- 科普文章（后台发布，前台科普页展示）
INSERT INTO article(title,content,cover_image) VALUES
('小麦春季田间管理要点','春季是小麦生长的关键时期，需注意返青期水分管理、追施返青肥、防治纹枯病等措施，确保苗齐苗壮。返青期浇水要适量，避免大水漫灌。','🌾'),
('玉米高产栽培技术指南','选用优良品种、合理密植、科学施肥是玉米高产的基础。播种前深耕整地，底肥以有机肥为主、化肥为辅。','🌽'),
('水稻节水灌溉技术','采用干湿交替灌溉技术可节水30%以上，同时提高水稻产量和品质。关键期保持浅水层，分蘖末期晒田。','🌾'),
('温室大棚温湿度调控策略','冬季温室需注意保温与通风的平衡，白天温度控制在25-28℃，夜间不低于12℃。湿度控制在60-80%。','🏠'),
('土壤pH值对作物生长的影响','大多数作物适宜在pH6.0-7.5的中性至微酸性土壤中生长。过酸的土壤可通过施用石灰来改良。','🪴');

SELECT 'farmer' k,COUNT(*) v FROM farmer_user UNION ALL SELECT 'crop',COUNT(*) FROM crop_type UNION ALL SELECT 'plot',COUNT(*) FROM land_plot UNION ALL SELECT 'weather',COUNT(*) FROM sim_weather UNION ALL SELECT 'growth',COUNT(*) FROM growth_record UNION ALL SELECT 'activity',COUNT(*) FROM activity UNION ALL SELECT 'order',COUNT(*) FROM service_order UNION ALL SELECT 'flow',COUNT(*) FROM service_flow UNION ALL SELECT 'media',COUNT(*) FROM activity_media UNION ALL SELECT 'plan',COUNT(*) FROM plant_plan UNION ALL SELECT 'article',COUNT(*) FROM article;

-- Additive migration; retains existing warnings and historical processing remarks.
CREATE TABLE IF NOT EXISTS admin_warn_followup (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    warn_id BIGINT NOT NULL,
    state VARCHAR(20) NOT NULL,
    note VARCHAR(500) NOT NULL,
    admin_id BIGINT NOT NULL,
    admin_name VARCHAR(100) NOT NULL,
    created_at BIGINT NOT NULL,
    INDEX idx_admin_warn (warn_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Existing installation upgrade. Back up the database before importing.
-- Does not recreate the database, reset passwords, or import historical demo operations.
-- Requires the existing zhongjie_farm database and ALTER/CREATE privileges.
-- MySQL DDL commits implicitly: this file is not an atomic rollback transaction.
-- Stop the application before importing. Do not use mysql --force: stop on errors.
-- Updated for the 2026-11-08 release; safe to rerun after a partial upgrade.
SET NAMES utf8mb4;
USE zhongjie_farm;

CREATE TABLE IF NOT EXISTS admin_info(admin_id BIGINT AUTO_INCREMENT PRIMARY KEY,admin_name VARCHAR(50) NOT NULL,login_account VARCHAR(50) NOT NULL UNIQUE,login_pass VARCHAR(128) NOT NULL,role_flag TINYINT DEFAULT 1,last_login DATETIME,create_time DATETIME DEFAULT CURRENT_TIMESTAMP)ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS crop_type(crop_id BIGINT AUTO_INCREMENT PRIMARY KEY,crop_name VARCHAR(50) NOT NULL,temp_min DECIMAL(5,2) NOT NULL,temp_max DECIMAL(5,2) NOT NULL,humidity_min DECIMAL(5,2) NOT NULL,humidity_max DECIMAL(5,2) NOT NULL,light_min INT DEFAULT 0,light_max INT DEFAULT 120000,growth_days INT NOT NULL,drought_threshold DECIMAL(5,2),flood_threshold DECIMAL(6,2),crop_desc VARCHAR(200),crop_image VARCHAR(300),create_time DATETIME DEFAULT CURRENT_TIMESTAMP)ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS farmer_user(farmer_id BIGINT AUTO_INCREMENT PRIMARY KEY,farmer_name VARCHAR(50) NOT NULL,phone VARCHAR(20) NOT NULL UNIQUE,login_code VARCHAR(10),login_pass VARCHAR(100) DEFAULT '$2a$10$R6Ovhypv3rb204Qz2cs7seFXY2WEje/kquXIxYhs/mSYkJJI/sU6q',village VARCHAR(100),plot_count TINYINT DEFAULT 0,farmer_status TINYINT DEFAULT 1,create_time DATETIME DEFAULT CURRENT_TIMESTAMP)ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS land_plot(plot_id BIGINT AUTO_INCREMENT PRIMARY KEY,plot_code VARCHAR(50) NOT NULL UNIQUE,plot_area DECIMAL(10,2) NOT NULL,farmer_id BIGINT DEFAULT 0,crop_id BIGINT,plot_lng DECIMAL(10,6),plot_lat DECIMAL(10,6),soil_type VARCHAR(20),plot_image VARCHAR(300),plot_status TINYINT DEFAULT 1,create_time DATETIME DEFAULT CURRENT_TIMESTAMP,INDEX idx_fid(farmer_id))ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS sim_weather(weather_id BIGINT AUTO_INCREMENT PRIMARY KEY,plot_id BIGINT NOT NULL,sim_time DATETIME NOT NULL,temperature DECIMAL(5,2) NULL,humidity DECIMAL(5,2) NULL,light_val INT NULL,rainfall DECIMAL(6,2) DEFAULT NULL,data_source VARCHAR(32) DEFAULT 'legacy_unknown',source_info TEXT NULL,warn_level TINYINT DEFAULT 0,create_time DATETIME DEFAULT CURRENT_TIMESTAMP,INDEX idx_pt(plot_id,sim_time))ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS warn_record(warn_id BIGINT AUTO_INCREMENT PRIMARY KEY,plot_id BIGINT NOT NULL,crop_id BIGINT,weather_id BIGINT,warn_kind VARCHAR(30) NOT NULL,trigger_val DECIMAL(6,2),real_val DECIMAL(6,2),warn_grade TINYINT DEFAULT 1,deal_flag TINYINT DEFAULT 0,farmer_ack TINYINT DEFAULT 0,deal_time DATETIME,deal_remark VARCHAR(200),create_time DATETIME DEFAULT CURRENT_TIMESTAMP)ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS adopt_request(request_id BIGINT AUTO_INCREMENT PRIMARY KEY,farmer_id BIGINT NOT NULL,plot_id BIGINT NOT NULL,crop_id BIGINT NOT NULL,req_status TINYINT DEFAULT 0,req_time DATETIME DEFAULT CURRENT_TIMESTAMP,deal_time DATETIME,deal_remark VARCHAR(200))ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS service_order(order_id BIGINT AUTO_INCREMENT PRIMARY KEY,plot_id BIGINT NOT NULL,farmer_id BIGINT NOT NULL,crop_id BIGINT,service_type VARCHAR(20) NOT NULL,order_status TINYINT DEFAULT 0,remark VARCHAR(200),create_time DATETIME DEFAULT CURRENT_TIMESTAMP,deal_time DATETIME,deal_remark VARCHAR(200),INDEX idx_fid(farmer_id),INDEX idx_status(order_status))ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS service_flow(flow_id BIGINT AUTO_INCREMENT PRIMARY KEY,order_id BIGINT NOT NULL,step_name VARCHAR(50) NOT NULL,flow_time DATETIME DEFAULT CURRENT_TIMESTAMP,description VARCHAR(300),image VARCHAR(300),video VARCHAR(300),operator VARCHAR(50),INDEX idx_oid(order_id))ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS growth_record(record_id BIGINT AUTO_INCREMENT PRIMARY KEY,plot_id BIGINT NOT NULL,crop_id BIGINT,stage VARCHAR(20) NOT NULL,record_time DATETIME NOT NULL,description TEXT,image VARCHAR(300),operator VARCHAR(50),create_time DATETIME DEFAULT CURRENT_TIMESTAMP,INDEX idx_plot(plot_id))ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS activity(activity_id BIGINT AUTO_INCREMENT PRIMARY KEY,title VARCHAR(100) NOT NULL,content VARCHAR(500),activity_time DATETIME,end_time DATETIME,location VARCHAR(100),capacity INT DEFAULT 0,signup_count INT DEFAULT 0,activity_status TINYINT DEFAULT 0,cover_image VARCHAR(300),create_time DATETIME DEFAULT CURRENT_TIMESTAMP)ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS activity_signup(signup_id BIGINT AUTO_INCREMENT PRIMARY KEY,activity_id BIGINT NOT NULL,farmer_id BIGINT NOT NULL,signup_time DATETIME DEFAULT CURRENT_TIMESTAMP,signup_status TINYINT DEFAULT 0,UNIQUE KEY uk_act_farmer(activity_id,farmer_id),INDEX idx_fid(farmer_id))ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS activity_media(media_id BIGINT AUTO_INCREMENT PRIMARY KEY,activity_id BIGINT NOT NULL,media_type TINYINT DEFAULT 0,media_url VARCHAR(300) NOT NULL,caption VARCHAR(200),create_time DATETIME DEFAULT CURRENT_TIMESTAMP,INDEX idx_aid(activity_id))ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS plant_plan(plan_id BIGINT AUTO_INCREMENT PRIMARY KEY,plot_id BIGINT NOT NULL,crop_id BIGINT,quality_flag TINYINT DEFAULT 0,public_flag TINYINT DEFAULT 0,plan_title VARCHAR(200) NOT NULL,plan_content TEXT,create_time DATETIME DEFAULT CURRENT_TIMESTAMP,INDEX idx_plot(plot_id))ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS article(article_id BIGINT AUTO_INCREMENT PRIMARY KEY,title VARCHAR(100) NOT NULL,content TEXT,cover_image VARCHAR(300),create_time DATETIME DEFAULT CURRENT_TIMESTAMP)ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Additive only. The Agent also creates this table lazily on first use.
-- If the application user lacks CREATE permission, run this with a migration account first.
CREATE TABLE IF NOT EXISTS ai_agent_run (
  id VARCHAR(36) PRIMARY KEY,
  farmer_id BIGINT NOT NULL,
  status VARCHAR(32) NOT NULL,
  created_at BIGINT NOT NULL,
  updated_at BIGINT NOT NULL,
  payload LONGTEXT NOT NULL,
  INDEX idx_agent_farmer (farmer_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;


SET @upgrade_sql = IF(NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='activity' AND COLUMN_NAME='end_time'), 'ALTER TABLE activity ADD COLUMN end_time DATETIME NULL', 'DO 0');
PREPARE upgrade_stmt FROM @upgrade_sql;
EXECUTE upgrade_stmt;
DEALLOCATE PREPARE upgrade_stmt;

SET @upgrade_sql = IF(NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='sim_weather' AND COLUMN_NAME='data_source'), 'ALTER TABLE sim_weather ADD COLUMN data_source VARCHAR(32) DEFAULT ''legacy_unknown''', 'DO 0');
PREPARE upgrade_stmt FROM @upgrade_sql;
EXECUTE upgrade_stmt;
DEALLOCATE PREPARE upgrade_stmt;

SET @upgrade_sql = IF(NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='sim_weather' AND COLUMN_NAME='source_info'), 'ALTER TABLE sim_weather ADD COLUMN source_info TEXT NULL', 'DO 0');
PREPARE upgrade_stmt FROM @upgrade_sql;
EXECUTE upgrade_stmt;
DEALLOCATE PREPARE upgrade_stmt;

SET @upgrade_sql = IF(EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='sim_weather' AND COLUMN_NAME='temperature' AND IS_NULLABLE='NO'), 'ALTER TABLE sim_weather MODIFY COLUMN temperature DECIMAL(5,2) NULL', 'DO 0');
PREPARE upgrade_stmt FROM @upgrade_sql;
EXECUTE upgrade_stmt;
DEALLOCATE PREPARE upgrade_stmt;

SET @upgrade_sql = IF(EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='sim_weather' AND COLUMN_NAME='humidity' AND IS_NULLABLE='NO'), 'ALTER TABLE sim_weather MODIFY COLUMN humidity DECIMAL(5,2) NULL', 'DO 0');
PREPARE upgrade_stmt FROM @upgrade_sql;
EXECUTE upgrade_stmt;
DEALLOCATE PREPARE upgrade_stmt;

SET @upgrade_sql = IF(EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='sim_weather' AND COLUMN_NAME='light_val' AND IS_NULLABLE='NO'), 'ALTER TABLE sim_weather MODIFY COLUMN light_val INT NULL', 'DO 0');
PREPARE upgrade_stmt FROM @upgrade_sql;
EXECUTE upgrade_stmt;
DEALLOCATE PREPARE upgrade_stmt;

SET @upgrade_sql = IF(EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='sim_weather' AND COLUMN_NAME='rainfall' AND IS_NULLABLE='NO'), 'ALTER TABLE sim_weather MODIFY COLUMN rainfall DECIMAL(6,2) NULL', 'DO 0');
PREPARE upgrade_stmt FROM @upgrade_sql;
EXECUTE upgrade_stmt;
DEALLOCATE PREPARE upgrade_stmt;

SET @upgrade_sql = IF(EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='growth_record' AND COLUMN_NAME='description' AND CHARACTER_MAXIMUM_LENGTH < 65535), 'ALTER TABLE growth_record MODIFY COLUMN description TEXT NULL', 'DO 0');
PREPARE upgrade_stmt FROM @upgrade_sql;
EXECUTE upgrade_stmt;
DEALLOCATE PREPARE upgrade_stmt;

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

-- Very old installations may not yet have password login or farmer acknowledgement.
-- No default password is assigned to existing accounts by this migration.
SET @upgrade_sql = IF(NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='farmer_user' AND COLUMN_NAME='login_pass'), 'ALTER TABLE farmer_user ADD COLUMN login_pass VARCHAR(100) NULL', 'DO 0');
PREPARE upgrade_stmt FROM @upgrade_sql;
EXECUTE upgrade_stmt;
DEALLOCATE PREPARE upgrade_stmt;

SET @upgrade_sql = IF(EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='farmer_user' AND COLUMN_NAME='login_pass' AND CHARACTER_MAXIMUM_LENGTH < 100), 'ALTER TABLE farmer_user MODIFY COLUMN login_pass VARCHAR(100) NULL', 'DO 0');
PREPARE upgrade_stmt FROM @upgrade_sql;
EXECUTE upgrade_stmt;
DEALLOCATE PREPARE upgrade_stmt;

SET @upgrade_sql = IF(EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='admin_info' AND COLUMN_NAME='login_pass' AND CHARACTER_MAXIMUM_LENGTH < 128), 'ALTER TABLE admin_info MODIFY COLUMN login_pass VARCHAR(128) NOT NULL', 'DO 0');
PREPARE upgrade_stmt FROM @upgrade_sql;
EXECUTE upgrade_stmt;
DEALLOCATE PREPARE upgrade_stmt;

SET @upgrade_sql = IF(NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='warn_record' AND COLUMN_NAME='farmer_ack'), 'ALTER TABLE warn_record ADD COLUMN farmer_ack TINYINT DEFAULT 0', 'DO 0');
PREPARE upgrade_stmt FROM @upgrade_sql;
EXECUTE upgrade_stmt;
DEALLOCATE PREPARE upgrade_stmt;

-- Allow different farmers to use the same field name; retain uniqueness per owner.
-- Add the replacement and drop old single-column unique indexes in ONE ALTER.
-- If duplicate names exist for one owner, the ALTER fails without deleting records.
SELECT farmer_id, plot_code, COUNT(*) AS duplicate_count
FROM land_plot GROUP BY farmer_id, plot_code HAVING COUNT(*) > 1;

SET @previous_group_concat_max_len = @@SESSION.group_concat_max_len;
SET SESSION group_concat_max_len = 65535;
SELECT GROUP_CONCAT(CONCAT('DROP INDEX `', REPLACE(index_name, '`', '``'), '`') SEPARATOR ', ')
INTO @drop_name_indexes
FROM (
  SELECT INDEX_NAME AS index_name
  FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='land_plot'
    AND NON_UNIQUE=0 AND INDEX_NAME <> 'PRIMARY'
  GROUP BY INDEX_NAME
  HAVING COUNT(*)=1 AND MAX(COLUMN_NAME)='plot_code'
) AS old_name_indexes;

SET @has_owner_name_index = EXISTS (
  SELECT 1 FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='land_plot' AND NON_UNIQUE=0
  GROUP BY INDEX_NAME
  HAVING COUNT(*)=2
    AND SUM(COLUMN_NAME='farmer_id' AND SUB_PART IS NULL)=1
    AND SUM(COLUMN_NAME='plot_code' AND SUB_PART IS NULL)=1
);
SET @name_index_changes = CONCAT_WS(', ',
  IF(@has_owner_name_index, NULL, 'ADD UNIQUE INDEX uk_plot_owner_name (farmer_id,plot_code)'),
  @drop_name_indexes);
SET @upgrade_sql = IF(LENGTH(@name_index_changes)>0,
  CONCAT('ALTER TABLE land_plot ', @name_index_changes), 'DO 0');
PREPARE upgrade_stmt FROM @upgrade_sql;
EXECUTE upgrade_stmt;
DEALLOCATE PREPARE upgrade_stmt;
SET SESSION group_concat_max_len = @previous_group_concat_max_len;

SELECT 'Schema upgrade complete; existing data retained' AS result;

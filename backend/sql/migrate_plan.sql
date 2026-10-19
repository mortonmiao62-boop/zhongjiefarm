-- 增量迁移：AI 智能种植方案表（已存在数据库时执行）
USE zhongjie_farm;

CREATE TABLE IF NOT EXISTS plant_plan(
  plan_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  plot_id BIGINT NOT NULL,
  crop_id BIGINT,
  quality_flag TINYINT DEFAULT 0,
  public_flag TINYINT DEFAULT 0,
  plan_title VARCHAR(200) NOT NULL,
  plan_content TEXT,
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_plot(plot_id)
)ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

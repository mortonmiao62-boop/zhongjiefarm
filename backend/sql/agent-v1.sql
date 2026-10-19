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

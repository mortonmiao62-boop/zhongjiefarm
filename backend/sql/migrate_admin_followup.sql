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

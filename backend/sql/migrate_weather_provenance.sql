-- Existing rows are preserved. Run only missing ADD COLUMN statements on partially upgraded databases.
ALTER TABLE sim_weather ADD COLUMN data_source VARCHAR(32) DEFAULT 'legacy_unknown';
ALTER TABLE sim_weather ADD COLUMN source_info TEXT NULL;
ALTER TABLE sim_weather MODIFY COLUMN temperature DECIMAL(5,2) NULL;
ALTER TABLE sim_weather MODIFY COLUMN humidity DECIMAL(5,2) NULL;
ALTER TABLE sim_weather MODIFY COLUMN light_val INT NULL;
ALTER TABLE sim_weather MODIFY COLUMN rainfall DECIMAL(6,2) NULL DEFAULT NULL;

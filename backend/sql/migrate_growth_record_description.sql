-- Keeps existing records. Safe to repeat when the column is already TEXT.
ALTER TABLE growth_record MODIFY COLUMN description TEXT NULL;

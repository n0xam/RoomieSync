ALTER TABLE week_plans ADD COLUMN end_date DATE;
UPDATE week_plans SET end_date = week + 6;
ALTER TABLE week_plans ALTER COLUMN end_date SET NOT NULL;
ALTER TABLE week_plans ADD CONSTRAINT plan_valid_period CHECK (end_date >= week);
ALTER TABLE week_plans DROP CONSTRAINT week_plans_household_id_week_key;
ALTER TABLE week_plans ADD CONSTRAINT plan_unique_period UNIQUE(household_id, week, end_date);

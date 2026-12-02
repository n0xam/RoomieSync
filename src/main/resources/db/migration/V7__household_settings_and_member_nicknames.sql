ALTER TABLE households
  ADD COLUMN heavy_work_threshold INTEGER NOT NULL DEFAULT 15
    CHECK (heavy_work_threshold BETWEEN 1 AND 10000);

CREATE TABLE member_nicknames (
  household_id BIGINT NOT NULL,
  account_id BIGINT NOT NULL,
  member_id BIGINT NOT NULL,
  nickname VARCHAR(80) NOT NULL CHECK (length(btrim(nickname)) BETWEEN 1 AND 80),
  PRIMARY KEY (household_id, account_id, member_id),
  FOREIGN KEY (household_id, account_id)
    REFERENCES memberships(household_id, account_id) ON DELETE CASCADE,
  FOREIGN KEY (household_id, member_id)
    REFERENCES members(household_id, id) ON DELETE CASCADE
);

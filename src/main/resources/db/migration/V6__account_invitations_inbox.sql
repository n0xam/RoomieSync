ALTER TABLE invitations ADD COLUMN invited_by_account_id BIGINT;

UPDATE invitations i
SET invited_by_account_id = (
  SELECT m.account_id
  FROM memberships m
  WHERE m.household_id = i.household_id AND m.role = 'ADMIN'
  ORDER BY m.account_id
  LIMIT 1
);

DELETE FROM invitations WHERE invited_by_account_id IS NULL;

ALTER TABLE invitations
  ALTER COLUMN invited_by_account_id SET NOT NULL,
  ADD CONSTRAINT invitations_invited_by_account_fk
    FOREIGN KEY (invited_by_account_id) REFERENCES accounts(id) ON DELETE CASCADE,
  DROP COLUMN token_hash,
  DROP COLUMN accepted_at;

CREATE INDEX invitations_email_expiry ON invitations(email, expires_at);

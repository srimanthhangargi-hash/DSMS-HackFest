-- @user: Srimanth
-- @intent: rollback created_at column

ALTER TABLE customer
DROP COLUMN created_at;

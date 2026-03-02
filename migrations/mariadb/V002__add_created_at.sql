-- @user: Srimanth
-- @intent: add created_at to customer

ALTER TABLE customer
ADD COLUMN created_at TIMESTAMP NULL;

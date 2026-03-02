-- @user: Srimanth
-- @intent: rollback users table updates from V004
-- @comment: restore previous seeded user names and emails

UPDATE users
SET name = 'Alice Johnson', email = 'alice.johnson@example.com'
WHERE id = 1001;

UPDATE users
SET name = 'Bob Smith', email = 'bob.smith@example.com'
WHERE id = 1002;

UPDATE users
SET name = 'Carol Lee', email = 'carol.lee@example.com'
WHERE id = 1003;

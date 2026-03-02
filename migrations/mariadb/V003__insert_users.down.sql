-- @user: Srimanth
-- @intent: rollback seeded users

DELETE FROM users
WHERE id IN (1001, 1002, 1003);

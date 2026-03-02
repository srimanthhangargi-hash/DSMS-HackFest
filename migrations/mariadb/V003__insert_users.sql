-- @user: Srimanth
-- @intent: seed users table

INSERT INTO users (id, name, email) VALUES
  (1001, 'Alice Johnson', 'alice.johnson@example.com'),
  (1002, 'Bob Smith', 'bob.smith@example.com'),
  (1003, 'Carol Lee', 'carol.lee@example.com')
ON DUPLICATE KEY UPDATE
  name = VALUES(name),
  email = VALUES(email);

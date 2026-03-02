-- @user: Srimanth
-- @intent: updating the users table
-- @comment: normalize existing seeded user names and emails

UPDATE users
SET name = 'Alice J', email = 'alice.j@example.com'
WHERE id = 1001;

UPDATE users
SET name = 'Bob S', email = 'bob.s@example.com'
WHERE id = 1002;

UPDATE users
SET name = 'Carol L', email = 'carol.l@example.com'
WHERE id = 1003;

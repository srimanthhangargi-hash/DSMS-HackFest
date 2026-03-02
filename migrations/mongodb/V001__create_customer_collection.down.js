// @user: Srimanth
// @intent: rollback customer collection and index

// Rollback for collection bootstrap
db.customer.dropIndex({ email: 1 });
db.customer.drop();

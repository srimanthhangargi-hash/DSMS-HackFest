// Rollback for collection bootstrap
db.customer.dropIndex({ email: 1 });
db.customer.drop();

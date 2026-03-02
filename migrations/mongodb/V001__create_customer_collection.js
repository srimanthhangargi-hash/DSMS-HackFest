// @user: Srimanth
// @intent: create customer collection and index

// Supported patterns:
// db.createCollection("name");
// db.<collection>.createIndex({ field: 1 });

db.createCollection("customer");
db.customer.createIndex({ email: 1 });

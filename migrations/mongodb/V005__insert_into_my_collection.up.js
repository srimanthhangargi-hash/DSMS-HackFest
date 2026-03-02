// @user: Srimanth
// @intent: add records into myCollection
// @comment: inserts baseline documents into myCollection

db.createCollection("myCollection");
db.runCommand({"insert":"myCollection","documents":[{"_id":5001,"name":"Alpha","status":"active"},{"_id":5002,"name":"Beta","status":"active"},{"_id":5003,"name":"Gamma","status":"inactive"}]});

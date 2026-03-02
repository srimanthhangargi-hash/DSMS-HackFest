// @user: Srimanth
// @intent: add more records into myCollection
// @comment: second batch insert for myCollection

db.createCollection("myCollection");
db.runCommand({"insert":"myCollection","documents":[{"_id":5004,"name":"Alpha-2","status":"active"},{"_id":5005,"name":"Beta-2","status":"active"},{"_id":5006,"name":"Gamma-2","status":"inactive"}]});

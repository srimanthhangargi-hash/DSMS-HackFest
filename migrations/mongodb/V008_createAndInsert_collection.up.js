// @user: Srimanth
// @intent: insert records into test.myCollection using use command
// @comment: demonstrates explicit db selection inside script

use testNewOne;
db.createCollection("myCollection");
db.runCommand({"insert":"myCollection","documents":[{"_id":5007,"name":"Delta","status":"active"},{"_id":5008,"name":"Epsilon","status":"inactive"}]});

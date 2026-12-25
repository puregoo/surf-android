package org.surfandroid.app;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.content.ContentValues;
final class ActionQueue implements AutoCloseable {
 private final SQLiteDatabase db;
 ActionQueue(Context c){
 db=c.openOrCreateDatabase("surf-actions.sqlite",Context.MODE_PRIVATE,null);
 db.execSQL("CREATE TABLE IF NOT EXISTS commands(account TEXT NOT NULL, command_id TEXT NOT NULL, kind TEXT NOT NULL, target TEXT NOT NULL, body TEXT NOT NULL, state TEXT NOT NULL, created INTEGER NOT NULL, PRIMARY KEY(account,command_id))");
 }
 boolean enqueue(String account,String id,String kind,String target,String body){
 if(account==null||account.isEmpty()||id==null||!id.matches("[A-Za-z0-9_-]{1,128}")||target==null||body==null||body.length()>16384)throw new IllegalArgumentException("Invalid command");
 if("messages.send".equals(kind)){if(!target.matches("(u2i|u2u)-[A-Za-z0-9_~-]{1,128}")||body.trim().isEmpty())throw new IllegalArgumentException("Invalid message");}
 else if("appointments.confirm".equals(kind)||"appointments.cancel".equals(kind)){if(!target.matches("[0-9]{1,32}")||!body.isEmpty())throw new IllegalArgumentException("Invalid booking");}
 else throw new IllegalArgumentException("Unknown action");
 ContentValues v=new ContentValues();v.put("account",account);v.put("command_id",id);v.put("kind",kind);v.put("target",target);v.put("body",body);v.put("state","pending");v.put("created",System.currentTimeMillis());
 return db.insertWithOnConflict("commands",null,v,SQLiteDatabase.CONFLICT_IGNORE)!=-1;
 }
 boolean transition(String account,String id,String from,String to){
 if(!(("pending".equals(from)&&"executing".equals(to))||("executing".equals(from)&&("succeeded".equals(to)||"uncertain".equals(to)||"failed".equals(to)))))throw new IllegalArgumentException("Invalid transition");
 ContentValues v=new ContentValues();v.put("state",to);
 return db.update("commands",v,"account=? AND command_id=? AND state=?",new String[]{account,id,from})==1;
 }
 void recoverInterrupted(){db.execSQL("UPDATE commands SET state='uncertain' WHERE state='executing'");}
 String state(String account,String id){try(Cursor c=db.rawQuery("SELECT state FROM commands WHERE account=? AND command_id=?",new String[]{account,id})){return c.moveToFirst()?c.getString(0):null;}}
 @Override public void close(){db.close();}
}

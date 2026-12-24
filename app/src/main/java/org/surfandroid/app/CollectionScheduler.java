package org.surfandroid.app;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
final class CollectionScheduler {
 private final SQLiteDatabase db;
 CollectionScheduler(Context c){db=c.openOrCreateDatabase("surf-collection.sqlite",Context.MODE_PRIVATE,null);db.execSQL("CREATE TABLE IF NOT EXISTS tasks(account TEXT NOT NULL, kind TEXT NOT NULL, target TEXT NOT NULL, revision INTEGER NOT NULL, PRIMARY KEY(account,kind,target))");db.execSQL("CREATE TABLE IF NOT EXISTS counters(account TEXT NOT NULL, source TEXT NOT NULL, value INTEGER NOT NULL, PRIMARY KEY(account,source))");}
 synchronized void enqueue(String account,String kind,String target){db.execSQL("INSERT OR IGNORE INTO tasks VALUES(?,?,?,0)",new Object[]{account,kind,target});db.execSQL("UPDATE tasks SET revision=revision+1 WHERE account=? AND kind=? AND target=?",new Object[]{account,kind,target});}
 synchronized void signal(String account,String source,int value){if(account==null||value<0)return;db.beginTransaction();try{Integer old=null;try(Cursor c=db.rawQuery("SELECT value FROM counters WHERE account=? AND source=?",new String[]{account,source})){if(c.moveToFirst())old=c.getInt(0);}db.execSQL("INSERT OR REPLACE INTO counters VALUES(?,?,?)",new Object[]{account,source,value});if(old==null||old!=value)enqueue(account,"dialogs","");db.setTransactionSuccessful();}finally{db.endTransaction();}}
 synchronized Task next(String account){try(Cursor c=db.rawQuery("SELECT kind,target,revision FROM tasks WHERE account=? ORDER BY CASE kind WHEN 'dialogs' THEN 0 WHEN 'messages' THEN 1 ELSE 2 END,rowid LIMIT 1",new String[]{account})){return c.moveToFirst()?new Task(account,c.getString(0),c.getString(1),c.getLong(2)):null;}}
 synchronized void complete(Task t){db.execSQL("DELETE FROM tasks WHERE account=? AND kind=? AND target=? AND revision=?",new Object[]{t.account,t.kind,t.target,t.revision});}
 synchronized void close(){db.close();}
 static final class Task{final String account,kind,target;final long revision;Task(String a,String k,String t,long r){account=a;kind=k;target=t;revision=r;}}
}

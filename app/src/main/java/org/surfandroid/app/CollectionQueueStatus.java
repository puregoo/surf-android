package org.surfandroid.app;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
final class CollectionQueueStatus {
 private static int count(SQLiteDatabase db,String sql,String account){try(Cursor q=db.rawQuery(sql,new String[]{account})){return q.moveToFirst()?q.getInt(0):0;}}
 static String read(Context c,String account){
 try(SQLiteDatabase db=c.openOrCreateDatabase("surf-collection.sqlite",Context.MODE_PRIVATE,null);SQLiteDatabase contacts=ClientStore.open(c)){
 db.execSQL("CREATE TABLE IF NOT EXISTS tasks(account TEXT NOT NULL,kind TEXT NOT NULL,target TEXT NOT NULL,revision INTEGER NOT NULL,PRIMARY KEY(account,kind,target))");
 db.execSQL("CREATE TABLE IF NOT EXISTS bookings(account TEXT NOT NULL,id TEXT NOT NULL,payload TEXT NOT NULL,PRIMARY KEY(account,id))");
 CollectionScheduler.createBookingProgress(db);
 int tasks=count(db,"SELECT COUNT(*) FROM tasks WHERE account=?",account);
 int bookings=count(db,"SELECT COUNT(*) FROM bookings WHERE account=?",account);
 int clients=count(contacts,"SELECT COUNT(*) FROM clients WHERE account=?",account);
 int missing=count(contacts,"SELECT COUNT(*) FROM clients WHERE account=? AND phone IS NULL",account);
 int pending=count(contacts,"SELECT COUNT(*) FROM contact_tasks WHERE account=? AND attempts<3",account);
 int paused=count(contacts,"SELECT COUNT(*) FROM contact_pause WHERE account=?",account);
 int partial=count(db,"SELECT COUNT(*) FROM booking_progress WHERE account=? AND state='partial'",account);
 int complete=count(db,"SELECT COUNT(*) FROM booking_progress WHERE account=? AND state='complete'",account);
 String state;
 if(partial>0||paused>0)state="Сбор неполный: проверьте журнал";
 else if(BrowserSession.busy()||tasks>0||pending>0)state="Сбор продолжается";
 else if(complete>0)state=missing==0?"Сбор завершён. Экспорт готов":"Сбор завершён с неполными контактами. Экспорт доступен";
 else state="Сбор ещё не подтверждён";
 return state+"; записи: "+bookings+", клиенты: "+clients+", без контакта: "+missing+", очередь: "+tasks+", контакты в очереди: "+pending;
 }
 }
}

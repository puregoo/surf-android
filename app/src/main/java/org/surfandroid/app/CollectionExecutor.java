package org.surfandroid.app;
import android.content.Context;
import org.json.*;
final class CollectionExecutor {
 private final Context context;
 CollectionExecutor(Context c){context=c.getApplicationContext();}
 void tick(){
 String account=ObservedEvent.verifiedAccount();
 if(account==null||BrowserSession.busy()||!BrowserSession.detached())return;
 CollectionScheduler.Task task;
 CollectionScheduler q=new CollectionScheduler(context);
 try{task=q.next(account);}finally{q.close();}
 if(task==null)return;
 if("dialogs".equals(task.kind)){
 BrowserSession.executeLocal(context,"https://www.avito.ru/profile/messenger","document.readyState",value->{if(value==null)DiagnosticLog.add("WARN","Dialog navigation failed; task retained");});
 }
 }
 static void observedDialogs(Context c,JSONArray rows)throws JSONException{
 String account=ObservedEvent.verifiedAccount();if(account==null)return;
 CollectionScheduler q=new CollectionScheduler(c);
 try{CollectionScheduler.Task task=q.next(account);if(task!=null&&"dialogs".equals(task.kind))q.commitDialogs(task,DialogCollector.recent(rows));}finally{q.close();}
 }
}

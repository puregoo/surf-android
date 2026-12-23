package org.surfandroid.app;
import java.util.ArrayDeque;
final class DiagnosticLog {
 private static final int LIMIT=500;
 private static final ArrayDeque<String> entries=new ArrayDeque<>();
 private static long revision;
 static synchronized void add(String category,String message){
 if(entries.size()==LIMIT)entries.removeFirst();
 String safe=message==null?"":message.replace('\n',' ').replace('\r',' ');
 if(safe.length()>512)safe=safe.substring(0,512);
 entries.addLast(System.currentTimeMillis()+" ["+category+"] "+safe);
 revision++;
 }
 static synchronized long revision(){return revision;}
 static synchronized String snapshot(){return android.text.TextUtils.join("\n",entries);}
 static synchronized void clear(){entries.clear();revision++;}
}

package org.surfandroid.app;
import java.util.ArrayDeque;
final class DiagnosticLog {
 private static final int LIMIT=500, CHAR_LIMIT=262144;
 private static int chars;
 private static long dropped;
 private static final ArrayDeque<String> entries=new ArrayDeque<>();
 private static long revision;
 static synchronized void add(String category,String message){
 
 ResearchLog.add(category,message);
 String safe=message==null?"":message.replace('\n',' ').replace('\r',' ');
 if(safe.length()>CHAR_LIMIT/2)safe=safe.substring(0,CHAR_LIMIT/2)+" [truncated]";
 String entry=new java.text.SimpleDateFormat("HH:mm:ss",java.util.Locale.ROOT).format(new java.util.Date())+" ["+category+"] "+safe;
 while(!entries.isEmpty()&&(entries.size()>=LIMIT||chars+entry.length()>CHAR_LIMIT)){chars-=entries.removeFirst().length();dropped++;}
 entries.addLast(entry);chars+=entry.length();
 revision++;
 }
 static synchronized long revision(){return revision;}
 static synchronized String snapshot(){return "Dropped entries: "+dropped+"\n"+android.text.TextUtils.join("\n",entries);}
 static synchronized String snapshot(String category){
 if("ALL".equals(category))return snapshot();
 StringBuilder out=new StringBuilder();
 for(String entry:entries){int pos=entry.indexOf(' ');if(pos>=0&&(entry.startsWith("["+category+"] ",pos+1)||("EVENTS".equals(category)&&(entry.startsWith("[MSG] ",pos+1)||entry.startsWith("[APPT] ",pos+1)||entry.startsWith("[PREVIEW] ",pos+1)))||("STATUS".equals(category)&&(entry.startsWith("[CORE] ",pos+1)||entry.startsWith("[WEB] ",pos+1)||entry.startsWith("[WARN] ",pos+1)))||("DEBUG".equals(category)&&(entry.startsWith("[DOM] ",pos+1)||entry.startsWith("[WARN] ",pos+1))))){if(out.length()>0)out.append('\n');out.append(entry);}}
 return out.toString();
 }
 static synchronized void clear(){entries.clear();chars=0;dropped=0;revision++;}
}

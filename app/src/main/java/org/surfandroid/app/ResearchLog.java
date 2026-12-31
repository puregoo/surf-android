package org.surfandroid.app;
import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;
final class ResearchLog {
 private static File file;
 private static final long LIMIT=8*1024*1024;
 static synchronized void init(Context c){if(BuildConfig.DEBUG){file=new File(c.getFilesDir(),"surf-research.jsonl");ResearchCatalog.init(c);}}
 static synchronized void add(String category,String message){
 if(file==null||!("ACTION".equals(category)||"RESEARCH".equals(category)||"LIFECYCLE".equals(category)))return;
 try{
 byte[] bytes=(new org.json.JSONObject().put("observation_id",java.util.UUID.randomUUID().toString()).put("time_ms",System.currentTimeMillis()).put("elapsed_ms",android.os.SystemClock.elapsedRealtime()).put("pid",android.os.Process.myPid()).put("build_revision",BuildConfig.BUILD_REVISION).put("category",category).put("detail",message).toString()+"\n").getBytes(StandardCharsets.UTF_8);
 if(bytes.length>LIMIT)return;
 if(file.length()+bytes.length>LIMIT){File previous=new File(file.getParentFile(),"surf-research.previous.jsonl");if(previous.exists()&&!previous.delete())return;if(!file.renameTo(previous))return;}
 try(FileOutputStream out=new FileOutputStream(file,true)){out.write(bytes);}
 }catch(Exception e){android.util.Log.w("SurfResearch","Research write failed");}
 }
 private static void copyLog(java.util.zip.ZipOutputStream zip,File source,String name)throws IOException{
 zip.putNextEntry(new java.util.zip.ZipEntry(name));
 try(InputStream in=new FileInputStream(source)){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)zip.write(buf,0,n);}
 zip.closeEntry();
 }
 static void export(Context c,android.net.Uri uri)throws IOException{
 try(OutputStream out=c.getContentResolver().openOutputStream(uri,"wt")){
 if(out==null)throw new IOException("No output stream");
 try(java.util.zip.ZipOutputStream zip=new java.util.zip.ZipOutputStream(out)){
 // Protect the rotating files only while copying them; never hold the log lock during database reads.
 synchronized(ResearchLog.class){
 if(file==null||!file.exists())throw new IOException("No research data");
 copyLog(zip,file,"research.jsonl");
 File previous=new File(file.getParentFile(),"surf-research.previous.jsonl");
 if(previous.exists())copyLog(zip,previous,"research.previous.jsonl");
 }
 zip.putNextEntry(new java.util.zip.ZipEntry("surf.sqlite"));
 ResearchStore.snapshot(c,zip);zip.closeEntry();
 CollectionScheduler.export(c,zip);ResearchCatalog.export(zip);
 }}
 }
 static synchronized void clear(){ResearchCatalog.clear();if(file!=null){file.delete();new File(file.getParentFile(),"surf-research.previous.jsonl").delete();}}
}

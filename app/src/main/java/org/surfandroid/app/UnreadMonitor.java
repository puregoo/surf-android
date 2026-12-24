package org.surfandroid.app;
import android.content.Context;
final class UnreadMonitor {
 static void signal(Context c,String source,int value){
 String account=ObservedEvent.verifiedAccount();
 if(account==null||value<0)return;
 CollectionScheduler queue=new CollectionScheduler(c);
 try{queue.signal(account,source,value);}finally{queue.close();}
 }
 static final String BADGE_SCRIPT="(()=>{const e=document.querySelector('[data-marker=\"tabbar/messages/counter-badge\"]');if(!e)return null;const t=e.textContent.trim();return /^[0-9]{1,9}$/.test(t)?Number(t):null})()";
}

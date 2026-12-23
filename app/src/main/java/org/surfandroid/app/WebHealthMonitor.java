package org.surfandroid.app;
import android.os.*;
import android.webkit.WebView;
import java.util.Random;
public final class WebHealthMonitor {
 public interface Listener {void result(boolean ok);}
 private final Handler h=new Handler(Looper.getMainLooper());
 private final Random random=new Random();
 private int generation;
 public void cancel(){generation++;h.removeCallbacksAndMessages(null);}
 public void probe(WebView web,Listener listener){
 cancel(); final int token=generation; int n=random.nextInt(1000000);
 h.postDelayed(()->{if(token==generation){cancel();listener.result(false);}},10000);
 web.evaluateJavascript("("+n+"*31+17)",value->{if(token!=generation)return;cancel();listener.result(Integer.toString(n*31+17).equals(value));});
 }
}

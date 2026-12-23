package org.surfandroid.app;
import android.net.Uri;
final class AvitoAdapter implements PlatformAdapter {
 public String id(){return "avito";}
 public String homeUrl(){return "https://www.avito.ru/";}
 public boolean allowsNavigation(Uri uri){
 String host=uri.getHost();
 return "https".equals(uri.getScheme())&&host!=null&&uri.getUserInfo()==null&&(uri.getPort()==-1||uri.getPort()==443)&&(host.equals("avito.ru")||host.endsWith(".avito.ru"));
 }
}

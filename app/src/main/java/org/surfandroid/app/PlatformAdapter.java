package org.surfandroid.app;
import android.net.Uri;
interface PlatformAdapter {
 String id();
 String homeUrl();
 boolean allowsNavigation(Uri uri);
}

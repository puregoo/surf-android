package org.surfandroid.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class DeviceCredentialStoreTest {
 @Test public void scopedCredentials()throws Exception{
 android.content.Context c=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
 DeviceCredentialStore store=new DeviceCredentialStore(c);
 String account="fixture-"+java.util.UUID.randomUUID(),host="example.invalid";
 try{
 store.save(account,host,"fixture-token");
 assertEquals("fixture-token",new DeviceCredentialStore(c).load(account,host));
 assertNull(store.load(account,"other.invalid"));
 assertNull(store.load(account+"B",host));
 store.revoke(account,host);assertNull(store.load(account,host));
 }finally{store.revoke(account,host);}
 }
}

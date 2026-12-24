package org.surfandroid.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class CredentialPurposeTest {
 @Test public void sameHostDifferentPurpose()throws Exception{
 android.content.Context c=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
 DeviceCredentialStore s=new DeviceCredentialStore(c);
 String a="fixture-"+java.util.UUID.randomUUID(),h="example.invalid";
 DeviceCredentialStore.Purpose boot=DeviceCredentialStore.Purpose.BOOTSTRAP,data=DeviceCredentialStore.Purpose.DATA;
 try{
 s.save(a,h,boot,"bootstrap-fixture");assertNull(s.load(a,h,data));
 s.save(a,h,data,"data-fixture");assertEquals("bootstrap-fixture",s.load(a,h,boot));
 s.save(a,h,data,"new-fixture");assertFalse(s.revokeIfCurrent(a,h,data,"data-fixture"));
 assertEquals("new-fixture",s.load(a,h,data));assertTrue(s.revokeIfCurrent(a,h,data,"new-fixture"));
 assertNull(s.load(a,h,data));assertEquals("bootstrap-fixture",s.load(a,h,boot));
 }finally{s.revoke(a,h,boot);s.revoke(a,h,data);}
 }
}

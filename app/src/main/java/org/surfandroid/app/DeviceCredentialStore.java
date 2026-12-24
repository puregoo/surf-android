package org.surfandroid.app;
import android.content.Context;
import android.security.keystore.*;
import android.util.Base64;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.nio.charset.StandardCharsets;
final class DeviceCredentialStore {
 private static final String ALIAS="surf.device.credentials.v1";
 private final android.content.SharedPreferences prefs;
 DeviceCredentialStore(Context c){prefs=c.getSharedPreferences("surf_device_credentials",Context.MODE_PRIVATE);}
 private static synchronized javax.crypto.SecretKey key(boolean create)throws Exception{
 KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
 java.security.Key existing=ks.getKey(ALIAS,null);
 if(existing instanceof javax.crypto.SecretKey)return (javax.crypto.SecretKey)existing;
 if(!create)throw new java.security.KeyStoreException("Credential key unavailable");
 KeyGenerator g=KeyGenerator.getInstance("AES","AndroidKeyStore");
 g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());return g.generateKey();
 }
 private static byte[] scope(String account,String host){if(account==null||!account.matches("[A-Za-z0-9_-]{1,128}")||host==null||!host.matches("[A-Za-z0-9.-]{1,253}"))throw new IllegalArgumentException("Invalid scope");return (account+"@"+host.toLowerCase(java.util.Locale.ROOT)).getBytes(StandardCharsets.UTF_8);}
 synchronized void save(String account,String host,String token)throws Exception{
 byte[] aad=scope(account,host);if(token==null||token.isEmpty()||token.length()>4096)throw new IllegalArgumentException("Invalid credential");
 Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key(true));cipher.updateAAD(aad);
 String value=Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP)+":"+Base64.encodeToString(cipher.doFinal(token.getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);
 if(!prefs.edit().putString(new String(aad,StandardCharsets.UTF_8),value).commit())throw new java.io.IOException("Credential persistence failed");
 }
 synchronized String load(String account,String host)throws Exception{
 byte[] aad=scope(account,host);String value=prefs.getString(new String(aad,StandardCharsets.UTF_8),null);if(value==null)return null;
 String[] parts=value.split(":",-1);if(parts.length!=2)throw new java.security.GeneralSecurityException("Invalid credential envelope");
 Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,Base64.decode(parts[0],Base64.NO_WRAP)));cipher.updateAAD(aad);
 return new String(cipher.doFinal(Base64.decode(parts[1],Base64.NO_WRAP)),StandardCharsets.UTF_8);
 }
 synchronized void revoke(String account,String host)throws java.io.IOException{if(!prefs.edit().remove(new String(scope(account,host),StandardCharsets.UTF_8)).commit())throw new java.io.IOException("Credential revocation failed");}
}

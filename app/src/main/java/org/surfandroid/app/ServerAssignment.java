package org.surfandroid.app;
import java.net.URL;
import java.security.*;
import java.nio.charset.StandardCharsets;
import org.json.*;
final class ServerAssignment {
 final String account,host;final URL endpoint;final long expires;
 private ServerAssignment(String account,String host,URL endpoint,long expires){this.account=account;this.host=host;this.endpoint=endpoint;this.expires=expires;}
 static ServerAssignment verify(String payload,byte[] signature,PublicKey trustedKey,String account,long now)throws Exception{
 if(trustedKey==null||payload==null||payload.length()>16384||signature==null||signature.length>1024)throw new GeneralSecurityException("Assignment unavailable");
 Signature verifier=Signature.getInstance("SHA256withRSA");verifier.initVerify(trustedKey);verifier.update(payload.getBytes(StandardCharsets.UTF_8));if(!verifier.verify(signature))throw new GeneralSecurityException("Assignment signature invalid");
 JSONObject o=new JSONObject(payload);if(o.getInt("schema_version")!=1||account==null||!account.matches("[A-Za-z0-9_-]{1,128}")||!account.equals(o.getString("account_id")))throw new GeneralSecurityException("Assignment scope invalid");
 long expiry=o.getLong("expires_at_ms");if(expiry<=now||expiry>now+86400000L)throw new GeneralSecurityException("Assignment expired or excessive TTL");
 URL u=new URL(o.getString("endpoint"));if(!"https".equals(u.getProtocol())||!u.getHost().matches("[A-Za-z0-9.-]{1,253}")||u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443)||!"/api/v1/events/batch".equals(u.getPath())||u.getQuery()!=null||u.getRef()!=null)throw new GeneralSecurityException("Assignment endpoint invalid");
 return new ServerAssignment(account,u.getHost(),u,expiry);
 }
}

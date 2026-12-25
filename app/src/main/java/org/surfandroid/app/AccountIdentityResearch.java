package org.surfandroid.app;
import org.json.*;
final class AccountIdentityResearch {
 private AccountIdentityResearch(){}
 static String script(){return InitialDataExtractor.script();}
 static void record(JSONObject result)throws JSONException{
 JSONObject report=result.optJSONObject("identity_matches");if(report==null)return;
 ResearchLog.add("RESEARCH",new JSONObject().put("scenario","account.identity.research").put("matches",report.getJSONArray("matches")).put("coverage",report.getJSONObject("coverage")).toString());
 }
}

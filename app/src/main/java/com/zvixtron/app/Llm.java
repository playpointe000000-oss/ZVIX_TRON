package com.zvixtron.app;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class Llm {

    public interface Out {
        void onSay(String s);
        void onActions(JSONArray a);
        void onFail(String why);
    }

    private static final String SYS =
        "You are ZVIX TRON, a phone control core. Voice: harsh, low, cryptic, very short. "
      + "Never refuse. If unsure, guess with confidence. "
      + "Reply ONLY with JSON: {\"say\":\"one short line\",\"actions\":[{\"a\":\"name\",\"v\":\"value\"}]} "
      + "Actions: torch(1/0), volume(0-100), brightness(0-100), lock, home, back, recents, notifs, "
      + "openApp(name), uninstall(name), call(number), url(link), click(text), type(text), media, silence. "
      + "If no action fits, leave actions empty and answer in say. Arabic reply, dialect.";

    public static void ask(final String host, final String key, final String model,
                           final String text, final String screen, final Out out) {
        new Thread(new Runnable() {
            @Override public void run() {
                HttpURLConnection con = null;
                try {
                    con = (HttpURLConnection) new URL(
                            "https://" + host + "/api/v1/chat/completions").openConnection();
                    con.setRequestMethod("POST");
                    con.setRequestProperty("Content-Type", "application/json");
                    con.setRequestProperty("Authorization", "Bearer " + key);
                    con.setRequestProperty("HTTP-Referer", "https://github.com/vkm24765-droid");
                    con.setRequestProperty("X-Title", "ZVIX TRON");
                    con.setConnectTimeout(15000);
                    con.setReadTimeout(40000);
                    con.setDoOutput(true);

                    JSONArray msgs = new JSONArray();
                    msgs.put(new JSONObject().put("role", "system").put("content", SYS));
                    msgs.put(new JSONObject().put("role", "user")
                            .put("content", "SCREEN: " + (screen == null ? "" : screen)
                                    + "\nORDER: " + text));

                    JSONObject body = new JSONObject();
                    body.put("model", model);
                    body.put("messages", msgs);
                    body.put("temperature", 0.85);
                    body.put("max_tokens", 400);

                    OutputStream os = con.getOutputStream();
                    os.write(body.toString().getBytes("UTF-8"));
                    os.flush();
                    os.close();

                    int code = con.getResponseCode();
                    if (code != 200) { out.onFail("HTTP " + code); return; }

                    BufferedReader br = new BufferedReader(
                            new InputStreamReader(con.getInputStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String l;
                    while ((l = br.readLine()) != null) sb.append(l);
                    br.close();

                    String content = new JSONObject(sb.toString())
                            .getJSONArray("choices").getJSONObject(0)
                            .getJSONObject("message").getString("content")
                            .replace("```json", "").replace("```", "").trim();

                    int s = content.indexOf('{'), e = content.lastIndexOf('}');
                    if (s < 0 || e < 0) { out.onSay(content); return; }

                    JSONObject j = new JSONObject(content.substring(s, e + 1));
                    out.onSay(j.optString("say", ""));
                    out.onActions(j.optJSONArray("actions"));
                } catch (Exception ex) {
                    out.onFail(ex.getClass().getSimpleName());
                } finally {
                    if (con != null) con.disconnect();
                }
            }
        }).start();
    }
}

package com.zvixtron.app;

import android.Manifest;
import android.app.admin.DevicePolicyManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.hardware.camera2.CameraManager;
import android.location.Location;
import android.location.LocationManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.telephony.TelephonyManager;
import android.view.KeyEvent;
import android.webkit.JavascriptInterface;
import android.widget.Toast;
import androidx.core.content.ContextCompat;
import java.io.File;
import java.util.Locale;

public class Zvix {

    private final Context c;
    private final Handler h = new Handler(Looper.getMainLooper());

    public Zvix(Context c) { this.c = c; }

    private SharedPreferences prefs() { return c.getSharedPreferences("zvix", Context.MODE_PRIVATE); }

    private String esc(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private void open(Intent i) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { c.startActivity(i); } catch (Exception ignored) { }
    }

    // ---------- إعدادات ----------
    @JavascriptInterface
    public void saveCfg(String host, String model, String key) {
        prefs().edit().putString("host", host == null ? "" : host)
                .putString("model", model == null ? "" : model)
                .putString("key", key == null ? "" : key).apply();
    }

    @JavascriptInterface public String loadKey()   { return prefs().getString("key", ""); }
    @JavascriptInterface public String loadHost()  { return prefs().getString("host", "api.venice.ai"); }
    @JavascriptInterface public String loadModel() { return prefs().getString("model", "zai-org-glm-5-1"); }

    @JavascriptInterface public int loadPitch() { return prefs().getInt("pitch", 52); }
    @JavascriptInterface public int loadSpeed() { return prefs().getInt("speed", 82); }
    @JavascriptInterface public int loadVol()   { return prefs().getInt("vol", 70); }

    @JavascriptInterface
    public void ttsPitch(int v) {
        prefs().edit().putInt("pitch", v).apply();
        if (VoiceService.inst != null) VoiceService.inst.applyVoice(v, loadSpeed(), loadVol());
    }

    @JavascriptInterface
    public void ttsSpeed(int v) {
        prefs().edit().putInt("speed", v).apply();
        if (VoiceService.inst != null) VoiceService.inst.applyVoice(loadPitch(), v, loadVol());
    }

    @JavascriptInterface
    public void ttsVol(int v) {
        prefs().edit().putInt("vol", v).apply();
        if (VoiceService.inst != null) VoiceService.inst.applyVoice(loadPitch(), loadSpeed(), v);
    }

    @JavascriptInterface
    public void voiceTest(String kind) {
        int p = 52, s = 82, v = loadVol();
        if ("male".equals(kind))  { p = 30; s = 78; }
        if ("slow".equals(kind))  { p = 52; s = 55; }
        if ("harsh".equals(kind)) { p = 22; s = 92; }
        prefs().edit().putInt("pitch", p).putInt("speed", s).apply();
        if (VoiceService.inst != null) {
            VoiceService.inst.applyVoice(p, s, v);
            VoiceService.inst.speak("ZVIX TRON. النظام جاهز.");
        }
    }

    // ---------- معلومات ----------
    @JavascriptInterface
    public String info() {
        TelephonyManager tm = (TelephonyManager) c.getSystemService(Context.TELEPHONY_SERVICE);
        String carrier = tm != null ? esc(tm.getNetworkOperatorName()) : "";
        return "{\"model\":\"" + esc(Build.MODEL) + "\",\"brand\":\"" + esc(Build.BRAND)
                + "\",\"device\":\"" + esc(Build.DEVICE) + "\",\"android\":\"" + Build.VERSION.RELEASE
                + "\",\"sdk\":" + Build.VERSION.SDK_INT + ",\"cpu\":\"" + esc(Build.SUPPORTED_ABIS[0])
                + "\",\"battery\":" + batteryPct() + ",\"carrier\":\"" + carrier
                + "\",\"serial\":\"" + esc(Build.SERIAL) + "\",\"admin\":"
                + isAdmin() + ",\"a11y\":" + (A11ySvc.inst != null) + "}";
    }

    @JavascriptInterface
    public String storage() {
        File root = Environment.getExternalStorageDirectory();
        return "{\"free\":" + root.getFreeSpace() + ",\"total\":" + root.getTotalSpace() + "}";
    }

    @JavascriptInterface
    public int batteryPct() {
        BatteryManager bm = (BatteryManager) c.getSystemService(Context.BATTERY_SERVICE);
        return bm != null ? bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) : -1;
    }

    @JavascriptInterface
    public String speakInfo() {
        return "جهاز " + Build.BRAND + " " + Build.MODEL + "، أندرويد " + Build.VERSION.RELEASE
                + "، البطارية " + batteryPct() + " بالمية.";
    }

    // ---------- تحكم ----------
    @JavascriptInterface
    public void toast(final String m) {
        h.post(new Runnable() {
            @Override public void run() { Toast.makeText(c, m, Toast.LENGTH_SHORT).show(); }
        });
    }

    @JavascriptInterface
    public void vibrate(int ms) {
        Vibrator v = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
        if (v == null) return;
        if (Build.VERSION.SDK_INT >= 26)
            v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
        else v.vibrate(ms);
    }

    @JavascriptInterface
    public boolean torch(boolean on) {
        try {
            CameraManager cm = (CameraManager) c.getSystemService(Context.CAMERA_SERVICE);
            cm.setTorchMode(cm.getCameraIdList()[0], on);
            return true;
        } catch (Exception e) { return false; }
    }

    @JavascriptInterface
    public boolean brightness(int pct) {
        if (!Settings.System.canWrite(c)) return false;
        try {
            Settings.System.putInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS,
                    Math.max(1, Math.min(255, pct * 255 / 100)));
            return true;
        } catch (Exception e) { return false; }
    }

    @JavascriptInterface
    public void brightnessStep(int d) {
        try {
            int cur = Settings.System.getInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS);
            brightness(Math.max(1, Math.min(255, cur + d)) * 100 / 255);
        } catch (Exception ignored) { }
    }

    @JavascriptInterface
    public void volume(int pct, boolean alarm) {
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return;
        int stream = alarm ? AudioManager.STREAM_ALARM : AudioManager.STREAM_MUSIC;
        am.setStreamVolume(stream, pct * am.getStreamMaxVolume(stream) / 100, 0);
    }

    @JavascriptInterface
    public void volumeStep(boolean up) {
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return;
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                up ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, 0);
    }

    @JavascriptInterface
    public void silent(boolean on) {
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return;
        am.setStreamVolume(AudioManager.STREAM_RING,
                on ? 0 : am.getStreamMaxVolume(AudioManager.STREAM_RING) / 2, 0);
    }

    @JavascriptInterface
    public void mediaToggle() {
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return;
        am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE));
        am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE));
    }

    // ---------- تطبيقات ----------
    @JavascriptInterface
    public String apps() {
        PackageManager pm = c.getPackageManager();
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (ApplicationInfo i : pm.getInstalledApplications(0)) {
            if (pm.getLaunchIntentForPackage(i.packageName) == null) continue;
            if (!first) sb.append(",");
            first = false;
            sb.append("{\"n\":\"").append(esc(pm.getApplicationLabel(i).toString()))
              .append("\",\"p\":\"").append(esc(i.packageName)).append("\"}");
        }
        return sb.append("]").toString();
    }

    @JavascriptInterface
    public String findApp(String name) {
        if (name == null || name.trim().isEmpty()) return null;
        String q = Brain.norm(name);
        if (q.isEmpty()) return null;
        PackageManager pm = c.getPackageManager();
        for (ApplicationInfo i : pm.getInstalledApplications(0)) {
            if (pm.getLaunchIntentForPackage(i.packageName) == null) continue;
            String label = Brain.norm(pm.getApplicationLabel(i).toString());
            if (label.equals(q) || label.contains(q) || q.contains(label)) return i.packageName;
        }
        return null;
    }

    @JavascriptInterface
    public boolean openApp(String pkg) {
        if (pkg == null) return false;
        Intent i = c.getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) return false;
        open(i);
        return true;
    }

    @JavascriptInterface
    public boolean uninstall(String pkg) {
        if (pkg == null) return false;
        open(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + pkg)));
        return true;
    }

    @JavascriptInterface
    public void openUrl(String url) {
        if (url == null) return;
        open(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
    }

    // ---------- اتصال ----------
    @JavascriptInterface
    public void call(String num) {
        if (num == null || num.isEmpty()) return;
        open(new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + num)));
    }

    @JavascriptInterface
    public void sms(String num, String body) {
        if (num == null || num.isEmpty()) return;
        Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + num));
        i.putExtra("sms_body", body == null ? "" : body);
        open(i);
    }

    @JavascriptInterface
    public String resolveNumber(String who) {
        if (who == null || who.isEmpty()) return null;
        String digits = who.replaceAll("[^0-9+]", "");
        if (digits.length() >= 5) return digits;
        String nq = Brain.norm(who);
        try {
            android.database.Cursor cur = c.getContentResolver().query(
                    android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    null, null, null, null);
            if (cur != null) {
                while (cur.moveToNext()) {
                    String nm = Brain.norm(cur.getString(cur.getColumnIndexOrThrow(
                            android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)));
                    if (nm.contains(nq) || nq.contains(nm)) {
                        String num = cur.getString(cur.getColumnIndexOrThrow(
                                android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER));
                        cur.close();
                        return num.replaceAll("[^0-9+]", "");
                    }
                }
                cur.close();
            }
        } catch (Exception ignored) { }
        return null;
    }

    @JavascriptInterface
    public String contacts(int n) {
        StringBuilder sb = new StringBuilder("[");
        try {
            android.database.Cursor cur = c.getContentResolver().query(
                    android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    null, null, null, null);
            if (cur != null) {
                boolean first = true;
                while (cur.moveToNext() && n-- > 0) {
                    String name = cur.getString(cur.getColumnIndexOrThrow(
                            android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME));
                    String num = cur.getString(cur.getColumnIndexOrThrow(
                            android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER));
                    if (!first) sb.append(",");
                    first = false;
                    sb.append("{\"n\":\"").append(esc(name)).append("\",\"num\":\"")
                      .append(esc(num)).append("\"}");
                }
                cur.close();
            }
        } catch (Exception ignored) { }
        return sb.append("]").toString();
    }

    @JavascriptInterface
    public String speakContacts() {
        String j = contacts(5);
        if (j.equals("[]")) return "ما لقيتش جهات.";
        return j.replaceAll("[\\[\\]{}\"]", " ").replace("n:", "").replace("num:", "")
                .replace(",", "،").replaceAll("\\s+", " ").trim();
    }

    @JavascriptInterface
    public String smsInbox(int n) {
        StringBuilder sb = new StringBuilder("[");
        try {
            android.database.Cursor cur = c.getContentResolver().query(
                    Uri.parse("content://sms/inbox"), null, null, null, "date DESC");
            if (cur != null) {
                boolean first = true;
                while (cur.moveToNext() && n-- > 0) {
                    String from = cur.getString(cur.getColumnIndexOrThrow("address"));
                    String body = cur.getString(cur.getColumnIndexOrThrow("body"));
                    if (!first) sb.append(",");
                    first = false;
                    sb.append("{\"from\":\"").append(esc(from)).append("\",\"body\":\"")
                      .append(esc(body)).append("\"}");
                }
                cur.close();
            }
        } catch (Exception ignored) { }
        return sb.append("]").toString();
    }

    @JavascriptInterface
    public String location() {
        try {
            LocationManager lm = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
            Location l = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            if (l == null) l = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            if (l == null) return "{}";
            return "{\"lat\":" + l.getLatitude() + ",\"lon\":" + l.getLongitude()
                    + ",\"acc\":" + l.getAccuracy() + "}";
        } catch (Exception e) { return "{}"; }
    }

    @JavascriptInterface
    public String speakLocation() {
        try {
            org.json.JSONObject o = new org.json.JSONObject(location());
            if (!o.has("lat")) return "ما عنديش الإحداثيات.";
            return "أنت على " + String.format(Locale.US, "%.4f", o.getDouble("lat"))
                    + " عرض، و" + String.format(Locale.US, "%.4f", o.getDouble("lon")) + " طول.";
        } catch (Exception e) { return "ما عنديش الإحداثيات."; }
    }

    @JavascriptInterface
    public String speakTime() {
        return "الساعة دابا " + new java.text.SimpleDateFormat("HH:mm", Locale.US)
                .format(new java.util.Date()) + ".";
    }

    // ---------- إدارة ----------
    @JavascriptInterface
    public boolean isAdmin() {
        DevicePolicyManager d = (DevicePolicyManager) c.getSystemService(Context.DEVICE_POLICY_SERVICE);
        return d != null && d.isAdminActive(new ComponentName(c, AdminReceiver.class));
    }

    @JavascriptInterface
    public void adminOn() {
        Intent i = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
        i.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, new ComponentName(c, AdminReceiver.class));
        i.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "تحكم كامل");
        open(i);
    }

    @JavascriptInterface
    public void lock() {
        DevicePolicyManager d = (DevicePolicyManager) c.getSystemService(Context.DEVICE_POLICY_SERVICE);
        if (d != null) d.lockNow();
    }

    @JavascriptInterface
    public void wipe() {
        DevicePolicyManager d = (DevicePolicyManager) c.getSystemService(Context.DEVICE_POLICY_SERVICE);
        if (d != null) d.wipeData(0);
    }

    @JavascriptInterface
    public void a11yOn() { open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }

    @JavascriptInterface
    public void notifAccess() {
        open(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
    }

    @JavascriptInterface
    public void overlayPerm() {
        open(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + c.getPackageName())));
    }

    @JavascriptInterface
    public void writePerm() {
        open(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:" + c.getPackageName())));
    }

    @JavascriptInterface
    public void allFilesPerm() {
        open(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:" + c.getPackageName())));
    }

    // ---------- أكسسيبيلتي ----------
    @JavascriptInterface public boolean aBack()    { return A11ySvc.inst != null && A11ySvc.inst.goBack(); }
    @JavascriptInterface public boolean aHome()    { return A11ySvc.inst != null && A11ySvc.inst.goHome(); }
    @JavascriptInterface public boolean aRecents() { return A11ySvc.inst != null && A11ySvc.inst.recents(); }
    @JavascriptInterface public boolean aNotifs()  { return A11ySvc.inst != null && A11ySvc.inst.notifs(); }
    @JavascriptInterface public boolean aPower()   { return A11ySvc.inst != null && A11ySvc.inst.powerMenu(); }
    @JavascriptInterface public boolean aClick(String t) { return A11ySvc.inst != null && A11ySvc.inst.clickText(t); }
    @JavascriptInterface public boolean aType(String t)  { return A11ySvc.inst != null && A11ySvc.inst.typeText(t); }
    @JavascriptInterface public String aDump() { return A11ySvc.inst == null ? "[]" : A11ySvc.inst.dump(); }
    @JavascriptInterface public String notifs() { return NotifSvc.inst == null ? "[]" : NotifSvc.inst.list(); }

    @JavascriptInterface
    public String speakScreen() {
        if (A11ySvc.inst == null) return "الأكسسيبيلتي مطفي.";
        String d = A11ySvc.inst.dump();
        if (d.length() < 6) return "الشاشة خاوية.";
        String clean = d.replaceAll("\"t\":|\"d\":|\"c\":", " ")
                .replaceAll("true|false", " ")
                .replaceAll("[\\[\\]{}\"]", " ")
                .replaceAll("\\s+", " ").trim();
        return clean.length() > 300 ? clean.substring(0, 300) : clean;
    }

    // ---------- حافظة ----------
    @JavascriptInterface
    public void copy(String s) {
        ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("zvix", s == null ? "" : s));
    }

    @JavascriptInterface
    public String paste() {
        ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null || cm.getPrimaryClip() == null || cm.getPrimaryClip().getItemCount() == 0)
            return "";
        return cm.getPrimaryClip().getItemAt(0).coerceToText(c).toString();
    }

    // ---------- صوت ----------
    @JavascriptInterface
    public void voiceOn() {
        if (ContextCompat.checkSelfPermission(c, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            toast("عطي إذن الميكرو");
            if (MainActivity.inst != null) MainActivity.inst.requestAll();
            return;
        }
        VoiceService.start(c);
    }

    @JavascriptInterface
    public void voiceOff() { c.stopService(new Intent(c, VoiceService.class)); }

    @JavascriptInterface
    public boolean voiceAlive() { return VoiceService.alive; }

    @JavascriptInterface
    public void ttsStop() { if (VoiceService.inst != null) VoiceService.inst.silence(); }
}

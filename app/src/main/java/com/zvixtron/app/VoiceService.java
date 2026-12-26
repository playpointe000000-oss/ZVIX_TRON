package com.zvixtron.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import androidx.core.app.ServiceCompat;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;

public class VoiceService extends Service implements RecognitionListener {

    public static VoiceService inst;
    public static volatile boolean alive = false;

    private static final String CH = "zvix_voice";
    private static final int NID = 77;

    private SpeechRecognizer sr;
    private Tts tts;
    private Brain brain;
    private Handler h;
    private volatile boolean listening;
    private volatile boolean speaking;

    @Override
    public void onCreate() {
        super.onCreate();
        inst = this;
        alive = true;
        h = new Handler(Looper.getMainLooper());
        tts = new Tts(this);
        tts.setPitch(prefs().getInt("pitch", 52));
        tts.setRate(prefs().getInt("speed", 82));
        tts.setVol(prefs().getInt("vol", 70));

        brain = new Brain(this, new Zvix(this), new Brain.Reply() {
            @Override public void onText(String speech) { speak(speech); }
            @Override public void onAction(String name) { push("act", name); }
        });
        foreground();
        sr = SpeechRecognizer.createSpeechRecognizer(this);
        sr.setRecognitionListener(this);
        h.postDelayed(new Runnable() { @Override public void run() { listen(); } }, 900);
    }

    private SharedPreferences prefs() { return getSharedPreferences("zvix", MODE_PRIVATE); }

    private void foreground() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) {
                NotificationChannel ch = new NotificationChannel(CH, "ZVIX", NotificationManager.IMPORTANCE_LOW);
                ch.setShowBadge(false);
                nm.createNotificationChannel(ch);
            }
        }
        PendingIntent pi = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CH) : new Notification.Builder(this);
        b.setContentTitle("ZVIX TRON")
         .setContentText("CORE ONLINE")
         .setSmallIcon(android.R.drawable.ic_btn_speak_now)
         .setContentIntent(pi)
         .setOngoing(true);

        try {
            ServiceCompat.startForeground(this, NID, b.build(),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        } catch (Exception e) {
            ServiceCompat.startForeground(this, NID, b.build(), 0);
        }
    }

    private Intent recIntent() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-DZ");
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-DZ");
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName());
        return i;
    }

    public void listen() {
        if (sr == null || speaking || listening) return;
        try {
            listening = true;
            sr.startListening(recIntent());
            push("state", "listening");
        } catch (Exception e) {
            listening = false;
            restart(1500);
        }
    }

    private void restart(long ms) {
        listening = false;
        if (!alive) return;
        h.postDelayed(new Runnable() { @Override public void run() { listen(); } }, ms);
    }

    public void silence() {
        if (tts != null) tts.stop();
        speaking = false;
        restart(300);
    }

    public void speak(String s) {
        if (s == null || s.isEmpty()) { restart(400); return; }
        speaking = true;
        if (sr != null) { try { sr.stopListening(); } catch (Exception ignored) { } }
        push("say", s);
        tts.say(s, new Tts.Done() {
            @Override public void onDone() { speaking = false; restart(350); }
        });
    }

    public void applyVoice(int pitch, int rate, int vol) {
        if (tts == null) return;
        tts.setPitch(pitch);
        tts.setRate(rate);
        tts.setVol(vol);
    }

    @Override public void onReadyForSpeech(Bundle p) { push("state", "listening"); }
    @Override public void onBeginningOfSpeech() { push("state", "hearing"); }
    @Override public void onRmsChanged(float v) { }
    @Override public void onBufferReceived(byte[] b) { }

    @Override
    public void onEndOfSpeech() {
        listening = false;
        push("state", "think");
    }

    @Override
    public void onError(int e) {
        listening = false;
        long d = (e == SpeechRecognizer.ERROR_NO_MATCH
                || e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) ? 300 : 1200;
        restart(d);
    }

    @Override
    public void onResults(Bundle b) {
        listening = false;
        ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (r == null || r.isEmpty()) { restart(300); return; }
        dispatch(r.get(0));
    }

    @Override
    public void onPartialResults(Bundle b) {
        ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (r != null && !r.isEmpty()) push("hear", r.get(0));
    }

    @Override public void onEvent(int t, Bundle p) { }

    private void dispatch(String text) {
        push("you", text);
        if (brain.handle(text)) { restart(400); return; }

        String key = prefs().getString("key", "");
        String host = prefs().getString("host", "api.venice.ai");
        String model = prefs().getString("model", "zai-org-glm-5-1");

        if (key.isEmpty()) {
            new Zvix(this).openUrl("https://www.google.com/search?q=" + Uri.encode(text));
            speak("ما عنديش مفتاح. قلبتها فالسؤال.");
            return;
        }

        String screen = A11ySvc.inst == null ? "" : A11ySvc.inst.dump();
        if (screen.length() > 1500) screen = screen.substring(0, 1500);

        Llm.ask(host, key, model, text, screen, new Llm.Out() {
            @Override public void onSay(String s) { if (s != null && !s.isEmpty()) speak(s); }
            @Override public void onActions(JSONArray a) { run(a); }
            @Override public void onFail(String why) { speak("الاتصال طاح. " + why); }
        });
    }

    private void run(JSONArray a) {
        if (a == null) return;
        Zvix z = new Zvix(this);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            String n = o.optString("a", "");
            String v = o.optString("v", "");
            try {
                switch (n) {
                    case "torch": z.torch(v.equals("1") || v.equals("true") || v.equals("on")); break;
                    case "volume": z.volume(Integer.parseInt(v), false); break;
                    case "brightness": z.brightness(Integer.parseInt(v)); break;
                    case "lock": z.lock(); break;
                    case "home": z.aHome(); break;
                    case "back": z.aBack(); break;
                    case "recents": z.aRecents(); break;
                    case "notifs": z.aNotifs(); break;
                    case "openApp": z.openApp(z.findApp(v)); break;
                    case "uninstall": z.uninstall(z.findApp(v)); break;
                    case "call": z.call(z.resolveNumber(v)); break;
                    case "url": z.openUrl(v); break;
                    case "click": z.aClick(v); break;
                    case "type": z.aType(v); break;
                    case "media": z.mediaToggle(); break;
                    case "silence": silence(); break;
                    default: break;
                }
            } catch (Exception ignored) { }
        }
    }

    private void push(String kind, String text) {
        if (MainActivity.inst != null) MainActivity.inst.push(kind, text);
    }

    @Override
    public int onStartCommand(Intent i, int f, int s) { return START_STICKY; }

    @Override
    public void onDestroy() {
        alive = false;
        if (inst == this) inst = null;
        if (sr != null) { sr.destroy(); sr = null; }
        if (tts != null) tts.close();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) { return null; }

    public static void start(Context c) {
        Intent i = new Intent(c, VoiceService.class);
        try {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
        } catch (Exception ignored) { }
    }
}

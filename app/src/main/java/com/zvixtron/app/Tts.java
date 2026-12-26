package com.zvixtron.app;

import android.content.Context;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import java.util.Locale;
import java.util.Set;

public class Tts implements TextToSpeech.OnInitListener {

    public interface Done { void onDone(); }

    private final TextToSpeech t;
    private volatile boolean ready;
    private volatile Done cb;

    private volatile float pitch = 0.52f;
    private volatile float rate = 0.82f;
    private volatile float vol = 0.7f;

    public Tts(Context c) {
        t = new TextToSpeech(c.getApplicationContext(), this);
    }

    @Override
    public void onInit(int status) {
        if (status != TextToSpeech.SUCCESS) return;
        try { t.setLanguage(new Locale("ar")); }
        catch (Exception e) { t.setLanguage(Locale.US); }

        apply();

        try {
            Voice best = null;
            Set<Voice> vs = t.getVoices();
            if (vs != null) {
                for (Voice v : vs) {
                    if (v.getLocale() == null) continue;
                    String l = v.getLocale().getLanguage();
                    if (!l.equals("ar") && !l.equals("en")) continue;
                    String n = v.getName().toLowerCase(Locale.ROOT);
                    if (best == null) best = v;
                    if (n.contains("male") || n.contains("deep") || n.contains("low")) {
                        best = v; break;
                    }
                }
            }
            if (best != null) t.setVoice(best);
        } catch (Exception ignored) { }

        t.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String u) { }
            @Override public void onDone(String u) { if (cb != null) cb.onDone(); }
            @Override public void onError(String u) { if (cb != null) cb.onDone(); }
        });

        ready = true;
    }

    private void apply() {
        try {
            t.setPitch(pitch);
            t.setSpeechRate(rate);
        } catch (Exception ignored) { }
    }

    public void setPitch(int pct) { pitch = Math.max(0.1f, pct / 100f); apply(); }
    public void setRate(int pct)  { rate = Math.max(0.2f, pct / 100f); apply(); }
    public void setVol(int pct)   { vol = Math.max(0f, Math.min(1f, pct / 100f)); }

    public void say(String text, Done d) {
        cb = d;
        if (!ready || text == null || text.isEmpty()) { if (d != null) d.onDone(); return; }
        Bundle b = new Bundle();
        b.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, vol);
        t.speak(text, TextToSpeech.QUEUE_FLUSH, b, "zvix");
    }

    public void stop() { try { t.stop(); } catch (Exception ignored) { } }
    public void close() { stop(); t.shutdown(); }
}

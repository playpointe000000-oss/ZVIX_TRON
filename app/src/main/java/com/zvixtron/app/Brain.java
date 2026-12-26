package com.zvixtron.app;

import android.content.Context;
import android.net.Uri;
import java.text.Normalizer;

public class Brain {

    public interface Reply {
        void onText(String speech);
        void onAction(String name);
    }

    private final Zvix z;
    private final Reply r;

    public Brain(Context c, Zvix z, Reply r) {
        this.z = z;
        this.r = r;
    }

    static String norm(String s) {
        if (s == null) return "";
        String x = s.trim().toLowerCase();
        x = x.replaceAll("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED]", "");
        x = x.replaceAll("\\u0640", "");
        x = x.replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
             .replace('ى', 'ي').replace('ؤ', 'و').replace('ئ', 'ي')
             .replace('ة', 'ه');
        x = Normalizer.normalize(x, Normalizer.Form.NFC);
        return x.replaceAll("\\s+", " ").trim();
    }

    public boolean handle(String raw) {
        String t = norm(raw);
        if (t.isEmpty()) return false;

        if (t.contains("سكت") || t.contains("اسكت") || t.contains("صمت") || t.contains("silence")) {
            z.ttsStop();
            return true;
        }

        if (t.contains("ضو الشاشه") || t.contains("السطوع") || t.contains("brightness")) {
            boolean down = t.contains("نقص") || t.contains("طفي") || t.contains("خف") || t.contains("down");
            z.brightnessStep(down ? -25 : 25);
            r.onText(down ? "خففت الشاشة." : "قويت الشاشة.");
            return true;
        }

        if (t.contains("ضو") || t.contains("فلاش") || t.contains("نور") || t.contains("flash")) {
            boolean off = t.contains("طفي") || t.contains("كفي") || t.contains("سكر") || t.contains("off");
            z.torch(!off);
            r.onText(off ? "الضو طافي." : "الضو شاعل.");
            r.onAction("flash");
            return true;
        }

        if (t.contains("ارفع الصوت") || t.contains("زيد الصوت") || t.contains("volume up")) {
            z.volumeStep(true); r.onText("زدت الصوت."); return true;
        }
        if (t.contains("نقص الصوت") || t.contains("حيد الصوت") || t.contains("volume down")) {
            z.volumeStep(false); r.onText("نقصت الصوت."); return true;
        }
        if (t.contains("صامت") || t.contains("mute")) {
            z.silent(true); r.onText("الهاتف صامت."); return true;
        }

        if (t.contains("قفل") || t.contains("سكر الهاتف") || t.contains("lock")) {
            z.lock(); r.onText("قفلت."); r.onAction("lock"); return true;
        }

        if (t.contains("الرئيسيه") || t.equals("هوم") || t.contains(" home")) {
            z.aHome(); r.onText("رحت للرئيسية."); return true;
        }
        if (t.contains("رجوع") || t.contains(" back")) {
            z.aBack(); return true;
        }
        if (t.contains("المهام") || t.contains("التطبيقات المفتوحه") || t.contains("recents")) {
            z.aRecents(); r.onText("المهام."); return true;
        }
        if (t.contains("الاشعارات") || t.contains("notifications")) {
            z.aNotifs(); return true;
        }

        if (t.contains("بطاريه") || t.contains("الشحن") || t.contains("battery")) {
            r.onText("البطارية " + z.batteryPct() + " بالمية."); return true;
        }

        if (t.contains("معلومات") || t.contains("الجهاز") || t.contains("device info")) {
            r.onText(z.speakInfo()); return true;
        }

        if (t.contains("وين راني") || t.contains("بلاصتي") || t.contains("موقعي") || t.contains("location")) {
            r.onText(z.speakLocation()); return true;
        }

        if (t.contains("الساعه") || t.contains("شحال") || t.contains(" time")) {
            r.onText(z.speakTime()); return true;
        }

        if (t.contains("اقرا الشاشه") || t.contains("شنو فالشاشه") || t.contains("read screen")) {
            r.onText(z.speakScreen()); return true;
        }

        if (t.startsWith("اضغط") || t.startsWith("انقر") || t.startsWith("click ")) {
            String target = t.replaceAll("^(اضغط على |اضغط |انقر على |انقر |click )", "").trim();
            if (!target.isEmpty()) {
                boolean ok = z.aClick(target);
                r.onText(ok ? "نقرت على " + target + "." : "ما لقيت " + target + " فالشاشة.");
                return true;
            }
        }

        if (t.startsWith("اكتب ") || t.startsWith("type ")) {
            String target = t.replaceAll("^(اكتب |type )", "").trim();
            if (!target.isEmpty()) { z.aType(target); r.onText("كتبت."); return true; }
        }

        if (t.startsWith("حل ") || t.startsWith("افتح ") || t.startsWith("شعل ")
                || t.startsWith("شغل ") || t.startsWith("open ")) {
            String name = t.replaceAll("^(حل |افتح |شعل |شغل |open )", "").trim();
            String pkg = z.findApp(name);
            if (pkg != null) { z.openApp(pkg); r.onText("حليت " + name + "."); return true; }
            z.openUrl("https://www.google.com/search?q=" + Uri.encode(name));
            r.onText("ما لقيتش " + name + "، قلبتهالك فالويب.");
            return true;
        }

        if (t.startsWith("حيد ") || t.startsWith("احذف ") || t.startsWith("uninstall ")) {
            String name = t.replaceAll("^(حيد |احذف |uninstall )", "").trim();
            String pkg = z.findApp(name);
            if (pkg != null) { z.uninstall(pkg); r.onText("فتحت حذف " + name + "."); return true; }
        }

        if (t.startsWith("عيط") || t.startsWith("اتصل") || t.startsWith("call ")) {
            String who = t.replaceAll("^(عيط على |عيط ل |عيط |اتصل ب |اتصل على |اتصل |call )", "").trim();
            String num = z.resolveNumber(who);
            if (num != null) { z.call(num); r.onText("كنعيط على " + who + "."); }
            else r.onText("ما لقيت الرقم تاع " + who + ".");
            return true;
        }

        if (t.contains("رساله") || t.contains("sms")) {
            r.onText("الرسائل فالواجهة، تحت خانة الاتصال.");
            return true;
        }

        if (t.contains("جهات") || t.contains("contacts")) {
            r.onText(z.speakContacts()); return true;
        }

        if (t.startsWith("قلب على ") || t.startsWith("ابحث ") || t.startsWith("search ")) {
            String q = t.replaceAll("^(قلب على |ابحث عن |ابحث |search )", "").trim();
            z.openUrl("https://www.google.com/search?q=" + Uri.encode(q));
            r.onText("كنقلب على " + q + ".");
            return true;
        }

        if (t.contains("الموسيقي") || t.contains("music")) {
            z.mediaToggle(); r.onText("بدلت الموسيقى."); return true;
        }

        return false;
    }
}

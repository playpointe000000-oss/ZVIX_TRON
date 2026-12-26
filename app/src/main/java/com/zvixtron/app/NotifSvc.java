package com.zvixtron.app;

import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

public class NotifSvc extends NotificationListenerService {

    public static NotifSvc inst;

    @Override public void onListenerConnected() { inst = this; }

    public String list() {
        if (inst == null) return "[]";
        StringBuilder sb = new StringBuilder("[");
        StatusBarNotification[] arr = getActiveNotifications();
        if (arr != null) {
            for (int i = 0; i < arr.length; i++) {
                if (i > 0) sb.append(",");
                CharSequence t = arr[i].getNotification().extras.getCharSequence("android.title");
                CharSequence x = arr[i].getNotification().extras.getCharSequence("android.text");
                sb.append("{\"pkg\":\"").append(arr[i].getPackageName())
                  .append("\",\"title\":\"").append(s(t))
                  .append("\",\"text\":\"").append(s(x)).append("\"}");
            }
        }
        return sb.append("]").toString();
    }

    private String s(CharSequence c) {
        return c == null ? "" : c.toString().replace("\"", "\\\"").replace("\n", " ");
    }
}

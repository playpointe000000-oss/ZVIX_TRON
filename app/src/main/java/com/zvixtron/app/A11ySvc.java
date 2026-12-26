package com.zvixtron.app;

import android.accessibilityservice.AccessibilityService;
import android.os.Bundle;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.ArrayList;
import java.util.List;

public class A11ySvc extends AccessibilityService {

    public static A11ySvc inst;

    @Override public void onServiceConnected() { inst = this; }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) { }
    @Override public void onInterrupt() { }
    @Override public void onDestroy() { if (inst == this) inst = null; super.onDestroy(); }

    public boolean goBack()    { return performGlobalAction(GLOBAL_ACTION_BACK); }
    public boolean goHome()    { return performGlobalAction(GLOBAL_ACTION_HOME); }
    public boolean recents()   { return performGlobalAction(GLOBAL_ACTION_RECENTS); }
    public boolean notifs()    { return performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS); }
    public boolean powerMenu() { return performGlobalAction(GLOBAL_ACTION_POWER_DIALOG); }

    public boolean clickText(String txt) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || txt == null) return false;
        List<AccessibilityNodeInfo> hits = root.findAccessibilityNodeInfosByText(txt);
        if (hits == null) return false;
        for (AccessibilityNodeInfo n : hits) {
            AccessibilityNodeInfo t = n;
            while (t != null) {
                if (t.isClickable()) return t.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                t = t.getParent();
            }
        }
        return false;
    }

    public boolean typeText(String txt) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || txt == null) return false;
        AccessibilityNodeInfo f = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (f == null) return false;
        Bundle b = new Bundle();
        b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, txt);
        return f.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
    }

    public String dump() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return "[]";
        List<String> out = new ArrayList<>();
        walk(root, out);
        return out.toString();
    }

    private void walk(AccessibilityNodeInfo n, List<String> out) {
        if (n == null || out.size() > 400) return;
        CharSequence txt = n.getText();
        CharSequence desc = n.getContentDescription();
        if (txt != null || desc != null) {
            out.add("{\"t\":\"" + esc(txt) + "\",\"d\":\"" + esc(desc)
                    + "\",\"c\":" + n.isClickable() + "}");
        }
        for (int i = 0; i < n.getChildCount(); i++) walk(n.getChild(i), out);
    }

    private String esc(CharSequence c) {
        if (c == null) return "";
        return c.toString().replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", " ").trim();
    }
}

package com.abangr.apphider;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.provider.Settings;
import android.view.accessibility.AccessibilityEvent;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import java.util.HashSet;
import java.util.Set;

public class AppLockService extends AccessibilityService {
    static volatile String unlocked;
    private Prefs prefs;
    private final Set<String> ime = new HashSet<>();

    static boolean enabled(Context c) {
        String s = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return s != null && s.contains(c.getPackageName() + "/");
    }

    @Override protected void onServiceConnected() {
        prefs = new Prefs(this);
        InputMethodManager m = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        for (InputMethodInfo i : m.getInputMethodList()) ime.add(i.getPackageName());
        registerReceiver(new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) { unlocked = null; }
        }, new IntentFilter(Intent.ACTION_SCREEN_OFF));
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || e.getPackageName() == null) return;
        String pkg = e.getPackageName().toString();
        if (pkg.equals(getPackageName()) || pkg.equals("com.android.systemui") || ime.contains(pkg)) return;
        if (pkg.equals(unlocked)) return;
        unlocked = null;
        if (prefs == null) prefs = new Prefs(this);
        if (prefs.hasSecret() && prefs.in("locked", pkg)) {
            Intent i = new Intent(this, LockActivity.class).putExtra("pkg", pkg)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
            startActivity(i);
        }
    }
    @Override public void onInterrupt() { }
}

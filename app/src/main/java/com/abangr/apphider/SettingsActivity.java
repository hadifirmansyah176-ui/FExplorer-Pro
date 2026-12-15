package com.abangr.apphider;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class SettingsActivity extends Activity {
    Prefs p;
    LinearLayout list;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = new Prefs(this);
        getWindow().setStatusBarColor(U.BG);
        getWindow().setNavigationBarColor(U.BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(U.BG);
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(U.dp(this, 16), U.dp(this, 28), U.dp(this, 16), U.dp(this, 16));
        FrameLayout back = new FrameLayout(this);
        back.setBackground(U.rr(this, U.CARD, 24));
        back.addView(U.icon(this, R.drawable.ic_back, U.TXT, 24), new FrameLayout.LayoutParams(U.dp(this, 24), U.dp(this, 24), Gravity.CENTER));
        back.setOnClickListener(v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(U.dp(this, 48), U.dp(this, 48)));
        TextView t = U.tv(this, "Settings", 26, U.TXT);
        bar.addView(t, U.lp(this, -2, -2, 16, 0, 0, 0));
        root.addView(bar);
        ScrollView sv = new ScrollView(this);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, 0, 0, U.dp(this, 24));
        sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }

    @Override protected void onResume() { super.onResume(); build(); }

    String typeLabel() {
        if (!p.hasSecret()) return "Not set";
        String t = p.lockType();
        return t.equals("pin") ? "PIN (4 digits)" : t.equals("password") ? "Password" : "Pattern";
    }

    void build() {
        list.removeAllViews();
        section("PRIVATE APPS SECURITY");
        group(
            item("123", "Current Lock Type", typeLabel(), null),
            item("123", "Use PIN", "4-digit code", v -> change("pin")),
            item("***", "Use Password", "Alphanumeric password", v -> change("password")),
            item("⠿", "Use Pattern", "Draw pattern to unlock", v -> change("pattern")));
        section("PERMISSIONS");
        group(
            item("♿", "Accessibility service", AppLockService.enabled(this) ? "Enabled (needed for Lock)" : "Disabled - tap to enable",
                v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))),
            item("🔔", "Notification access", "Needed to block notifications",
                v -> { try { startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")); } catch (Exception e) { } }));
        section("ABOUT");
        group(item("ⓘ", "About", "AppHideR V.1.0", v -> about()));
    }

    void section(String s) {
        TextView t = U.tv(this, s, 15, U.ACC);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setPadding(U.dp(this, 28), U.dp(this, 20), U.dp(this, 28), U.dp(this, 10));
        list.addView(t);
    }

    void group(View... items) {
        LinearLayout g = new LinearLayout(this);
        g.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < items.length; i++) {
            float top = i == 0 ? 28 : 4, bot = i == items.length - 1 ? 28 : 4;
            items[i].setBackground(U.rr(this, U.CARD, top, top, bot, bot));
            g.addView(items[i], U.lp(this, -1, -2, 0, 0, 0, 2));
        }
        list.addView(g, U.lp(this, -1, -2, 0, 0, 0, 0));
    }

    View item(String glyph, String title, String sub, View.OnClickListener click) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        int pd = U.dp(this, 22);
        r.setPadding(pd, U.dp(this, 20), pd, U.dp(this, 20));
        TextView g = U.tv(this, glyph, 18, U.SUB);
        g.setGravity(Gravity.CENTER);
        r.addView(g, new LinearLayout.LayoutParams(U.dp(this, 40), -2));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView a = U.tv(this, title, 20, U.TXT);
        a.setTypeface(null, android.graphics.Typeface.BOLD);
        col.addView(a);
        col.addView(U.tv(this, sub, 16, U.SUB));
        r.addView(col, U.lp(this, -2, -2, 14, 0, 0, 0));
        if (click != null) r.setOnClickListener(click);
        return r;
    }

    void change(String type) {
        Runnable set = () -> AuthView.setNew(this, p, type, () -> { U.toast(this, "Lock saved"); build(); }, null);
        if (p.hasSecret()) AuthView.verify(this, p, set, null); else set.run();
    }

    void about() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        int pd = U.dp(this, 24);
        l.setPadding(pd, pd, pd, pd);
        TextView a = U.tv(this, "AppHideR", 24, Color_WHITE());
        a.setTypeface(null, android.graphics.Typeface.BOLD);
        l.addView(a, U.lp(this, -2, -2, 0, 0, 0, 12));
        l.addView(U.tv(this,
            "insipirasi dari aplikasi Sandbox (CrDroid)\n\n"
            + "Aplikasi ini hanya untuk hiburan Pribadi tidak dijual belikan.\n"
            + "Versi saat ini : V.1.0.\n"
            + "By.Anonim 12/2026.\n"
            + "Abang R.", 16, U.TXT));
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("About").setView(l).setPositiveButton("OK", null).show();
    }
    static int Color_WHITE() { return 0xFFFFFFFF; }
}

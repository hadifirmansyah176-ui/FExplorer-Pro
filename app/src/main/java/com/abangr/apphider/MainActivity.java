package com.abangr.apphider;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MainActivity extends Activity {
    static class AppItem { String pkg, orig, label; Drawable icon; boolean system; }

    Prefs prefs;
    boolean showSys;
    int tab;
    final List<AppItem> all = new ArrayList<>(), shown = new ArrayList<>();
    FrameLayout content;
    LinearLayout nav;
    TextView countTv, sysBtn;
    BaseAdapter adapter;
    View appsView;

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        prefs = new Prefs(this);
        getWindow().setStatusBarColor(U.BG);
        getWindow().setNavigationBarColor(U.CARD);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(U.BG);
        TextView t = U.tv(this, "App Hide R", 34, Color.WHITE);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(U.dp(this, 20), U.dp(this, 36), U.dp(this, 20), U.dp(this, 24));
        root.addView(t);
        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        nav = new LinearLayout(this);
        nav.setBackgroundColor(U.CARD);
        nav.setPadding(0, U.dp(this, 10), 0, U.dp(this, 10));
        root.addView(nav, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
        appsView = buildApps();
        show(0);
        load();
    }

    @Override protected void onResume() {
        super.onResume();
        if (adapter != null) adapter.notifyDataSetChanged();
        if (tab == 1) show(1);
    }

    // ---------- navigation ----------
    void show(int i) {
        tab = i;
        content.removeAllViews();
        content.addView(i == 0 ? appsView : buildNotif());
        nav.removeAllViews();
        int[] ic = {R.drawable.ic_apps, R.drawable.ic_bell, R.drawable.ic_settings};
        String[] lb = {"Apps", "Notifications", "Setting"};
        for (int k = 0; k < 3; k++) {
            final int idx = k;
            LinearLayout c = new LinearLayout(this);
            c.setOrientation(LinearLayout.VERTICAL);
            c.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout pill = new LinearLayout(this);
            pill.setGravity(Gravity.CENTER);
            pill.setPadding(U.dp(this, 20), U.dp(this, 4), U.dp(this, 20), U.dp(this, 4));
            if (tab == k) pill.setBackground(U.rr(this, U.PILL, 16));
            pill.addView(U.icon(this, ic[k], tab == k ? Color.WHITE : U.SUB, 24));
            c.addView(pill);
            c.addView(U.tv(this, lb[k], 14, tab == k ? Color.WHITE : U.SUB), U.lp(this, -2, -2, 0, 4, 0, 0));
            c.setOnClickListener(v -> {
                if (idx == 2) startActivity(new Intent(this, SettingsActivity.class)); else show(idx);
            });
            nav.addView(c, new LinearLayout.LayoutParams(0, -2, 1));
        }
    }

    // ---------- app list ----------
    void load() {
        new Thread(() -> {
            PackageManager pm = getPackageManager();
            List<AppItem> r = new ArrayList<>();
            List<ApplicationInfo> l;
            try { l = pm.getInstalledApplications(PackageManager.GET_UNINSTALLED_PACKAGES); }
            catch (Exception e) { l = pm.getInstalledApplications(0); }
            for (ApplicationInfo ai : l) {
                if (ai.packageName.equals(getPackageName())) continue;
                boolean hid = prefs.in("hidden", ai.packageName);
                if (!hid && pm.getLaunchIntentForPackage(ai.packageName) == null) continue;
                AppItem a = new AppItem();
                a.pkg = ai.packageName;
                try { a.orig = ai.loadLabel(pm).toString(); a.icon = ai.loadIcon(pm); }
                catch (Exception e) { a.orig = a.pkg; }
                a.system = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0 && (ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0;
                String al = prefs.alias(a.pkg);
                a.label = al.isEmpty() ? a.orig : al;
                r.add(a);
            }
            Collections.sort(r, (x, y) -> x.label.compareToIgnoreCase(y.label));
            runOnUiThread(() -> { all.clear(); all.addAll(r); filter(); });
        }).start();
    }

    void filter() {
        shown.clear();
        for (AppItem a : all) if (showSys || !a.system) shown.add(a);
        countTv.setText("(" + shown.size() + ")");
        sysBtn.setText(showSys ? "Hide System Apps" : "Show System Apps");
        adapter.notifyDataSetChanged();
        if (tab == 1) show(1);
    }

    View buildApps() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        LinearLayout h = new LinearLayout(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setPadding(U.dp(this, 16), 0, U.dp(this, 16), U.dp(this, 16));
        h.addView(U.icon(this, R.drawable.ic_apps, U.SUB, 22));
        h.addView(U.tv(this, "All Apps", 20, U.SUB), U.lp(this, -2, -2, 12, 0, 0, 0));
        countTv = U.tv(this, "(0)", 16, U.SUB);
        h.addView(countTv, U.lp(this, -2, -2, 10, 0, 0, 0));
        View sp = new View(this);
        h.addView(sp, new LinearLayout.LayoutParams(0, 1, 1));
        sysBtn = U.tv(this, "Show System Apps", 15, U.TXT);
        sysBtn.setBackground(U.outline(this, U.SUB, 20));
        sysBtn.setPadding(U.dp(this, 22), U.dp(this, 10), U.dp(this, 22), U.dp(this, 10));
        sysBtn.setOnClickListener(x -> { showSys = !showSys; filter(); });
        h.addView(sysBtn);
        v.addView(h);
        GridView g = new GridView(this);
        g.setNumColumns(4);
        g.setVerticalSpacing(U.dp(this, 18));
        g.setPadding(U.dp(this, 8), U.dp(this, 8), U.dp(this, 8), U.dp(this, 8));
        g.setClipToPadding(false);
        adapter = new BaseAdapter() {
            public int getCount() { return shown.size(); }
            public Object getItem(int i) { return shown.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View cv, ViewGroup p) {
                AppItem a = shown.get(i);
                LinearLayout c = new LinearLayout(MainActivity.this);
                c.setOrientation(LinearLayout.VERTICAL);
                c.setGravity(Gravity.CENTER_HORIZONTAL);
                c.setPadding(U.dp(MainActivity.this, 4), 0, U.dp(MainActivity.this, 4), 0);
                ImageView iv = new ImageView(MainActivity.this);
                iv.setImageDrawable(a.icon);
                c.addView(iv, new LinearLayout.LayoutParams(U.dp(MainActivity.this, 48), U.dp(MainActivity.this, 48)));
                TextView t = U.tv(MainActivity.this, a.label, 13, Color.WHITE);
                t.setSingleLine();
                t.setEllipsize(TextUtils.TruncateAt.END);
                t.setGravity(Gravity.CENTER);
                c.addView(t, U.lp(MainActivity.this, -1, -2, 0, 8, 0, 0));
                if (prefs.in("hidden", a.pkg)) c.setAlpha(0.45f);
                return c;
            }
        };
        g.setAdapter(adapter);
        g.setOnItemClickListener((pp, vv, pos, id) -> showSheet(shown.get(pos)));
        v.addView(g, new LinearLayout.LayoutParams(-1, 0, 1));
        return v;
    }

    View buildNotif() {
        ScrollView sv = new ScrollView(this);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        int pd = U.dp(this, 16);
        l.setPadding(pd, 0, pd, pd);
        l.addView(U.tv(this, "Notifications of hidden apps (and apps switched on below) are removed. Needs Notification access.", 14, U.SUB));
        TextView b = U.tv(this, "Open Notification access", 15, U.TXT);
        b.setBackground(U.outline(this, U.SUB, 20));
        b.setPadding(U.dp(this, 22), U.dp(this, 10), U.dp(this, 22), U.dp(this, 10));
        b.setOnClickListener(x -> {
            try { startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")); } catch (Exception e) { }
        });
        l.addView(b, U.lp(this, -2, -2, 0, 12, 0, 12));
        for (AppItem a : shown) {
            LinearLayout r = new LinearLayout(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(U.dp(this, 4), U.dp(this, 8), U.dp(this, 4), U.dp(this, 8));
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(a.icon);
            r.addView(iv, new LinearLayout.LayoutParams(U.dp(this, 40), U.dp(this, 40)));
            TextView t = U.tv(this, a.label, 17, Color.WHITE);
            t.setSingleLine();
            t.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1);
            tp.setMargins(U.dp(this, 14), 0, U.dp(this, 8), 0);
            r.addView(t, tp);
            Switch sw = new Switch(this);
            sw.setChecked(prefs.in("notif", a.pkg));
            sw.setOnCheckedChangeListener((bv, on) -> prefs.put("notif", a.pkg, on));
            r.addView(sw);
            l.addView(r);
        }
        sv.addView(l);
        return sv;
    }

    // ---------- bottom sheet ----------
    LinearLayout swRow(String title, int ic, boolean on, CompoundButton.OnCheckedChangeListener l, GradientDrawable bg) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setBackground(bg);
        int p = U.dp(this, 20);
        r.setPadding(p, U.dp(this, 16), p, U.dp(this, 16));
        if (ic != 0) r.addView(U.icon(this, ic, U.SUB, 24));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1);
        if (ic != 0) tp.setMargins(U.dp(this, 20), 0, 0, 0);
        r.addView(U.tv(this, title, 18, U.TXT), tp);
        Switch s = new Switch(this);
        s.setChecked(on);
        s.setOnCheckedChangeListener((bv, v) -> { if (bv.getTag() == null) l.onCheckedChanged(bv, v); });
        r.setOnClickListener(v -> { if (s.isEnabled()) s.toggle(); });
        r.addView(s);
        return r;
    }

    static void silent(CompoundButton b, boolean v) {
        b.setTag(1);
        b.setChecked(v);
        b.setTag(null);
    }

    View expand(String title, View body) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(U.rr(this, U.CARD, 24));
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        int p = U.dp(this, 20);
        head.setPadding(p, U.dp(this, 16), p, U.dp(this, 16));
        TextView t = U.tv(this, title, 18, U.ACC);
        t.setTypeface(null, Typeface.BOLD);
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        FrameLayout ch = new FrameLayout(this);
        ch.setBackground(U.rr(this, 0xFF2F4358, 20));
        ImageView ci = U.icon(this, R.drawable.ic_chevron, U.TXT, 20);
        ch.addView(ci, new FrameLayout.LayoutParams(U.dp(this, 20), U.dp(this, 20), Gravity.CENTER));
        head.addView(ch, new LinearLayout.LayoutParams(U.dp(this, 40), U.dp(this, 32)));
        body.setVisibility(View.GONE);
        head.setOnClickListener(v -> {
            boolean open = body.getVisibility() == View.VISIBLE;
            body.setVisibility(open ? View.GONE : View.VISIBLE);
            ci.setRotation(open ? 0 : 180);
        });
        card.addView(head);
        card.addView(body);
        return card;
    }

    void showSheet(AppItem a) {
        Dialog d = new Dialog(this, R.style.Sheet);
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setBackground(U.rr(this, U.SHEET, 28, 28, 0, 0));
        int p = U.dp(this, 16);
        r.setPadding(p, U.dp(this, 12), p, p);
        View hd = new View(this);
        hd.setBackground(U.rr(this, U.SUB, 2));
        LinearLayout.LayoutParams hp = U.lp(this, U.dp(this, 40), U.dp(this, 4), 0, 0, 0, 16);
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        r.addView(hd, hp);

        // header card
        LinearLayout h = new LinearLayout(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setBackground(U.rr(this, U.CARD, 28));
        h.setPadding(p, p, p, p);
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(a.icon);
        h.addView(iv, new LinearLayout.LayoutParams(U.dp(this, 48), U.dp(this, 48)));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(U.tv(this, a.label, 20, Color.WHITE));
        TextView pk = U.tv(this, a.pkg, 13, U.SUB);
        pk.setSingleLine();
        pk.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(pk);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, -2, 1);
        cp.setMargins(U.dp(this, 16), 0, U.dp(this, 8), 0);
        h.addView(col, cp);
        FrameLayout ob = new FrameLayout(this);
        ob.setBackground(U.rr(this, 0xFF34495F, 24));
        ob.addView(U.icon(this, R.drawable.ic_open, Color.WHITE, 22), new FrameLayout.LayoutParams(U.dp(this, 22), U.dp(this, 22), Gravity.CENTER));
        ob.setOnClickListener(v -> {
            Intent i = getPackageManager().getLaunchIntentForPackage(a.pkg);
            if (i == null) U.toast(this, "App is hidden or has no launcher");
            else { d.dismiss(); startActivity(i); }
        });
        h.addView(ob, new LinearLayout.LayoutParams(U.dp(this, 48), U.dp(this, 48)));
        r.addView(h, U.lp(this, -1, -2, 0, 0, 0, 12));

        // Lock + Hide
        LinearLayout lh = new LinearLayout(this);
        lh.setOrientation(LinearLayout.VERTICAL);
        lh.addView(swRow("Lock", R.drawable.ic_lock, prefs.in("locked", a.pkg), (bv, on) -> {
            if (!on) { prefs.put("locked", a.pkg, false); return; }
            Runnable ok = () -> {
                prefs.put("locked", a.pkg, true);
                U.toast(this, "Locked");
                if (!AppLockService.enabled(this)) askAccessibility();
            };
            if (prefs.hasSecret()) ok.run();
            else AuthView.setNew(this, prefs, "pin", ok, () -> silent(bv, false));
        }, U.rr(this, U.CARD, 24, 24, 4, 4)), U.lp(this, -1, -2, 0, 0, 0, 2));
        lh.addView(swRow("Hide", R.drawable.ic_eye_off, prefs.in("hidden", a.pkg), (bv, on) -> {
            bv.setEnabled(false);
            U.toast(this, "Waiting for root (allow it in Magisk)...");
            new Thread(() -> {
                boolean ok = on ? Shell.hide(a.pkg, prefs.in("fstop", a.pkg)) : Shell.unhide(a.pkg);
                runOnUiThread(() -> {
                    bv.setEnabled(true);
                    if (ok) { prefs.put("hidden", a.pkg, on); U.toast(this, on ? "Hidden" : "Unhidden"); }
                    else { silent(bv, !on); U.toast(this, "Failed. Root access (Magisk) is required."); }
                    adapter.notifyDataSetChanged();
                });
            }).start();
        }, U.rr(this, U.CARD, 4, 4, 24, 24)), U.lp(this, -1, -2, 0, 0, 0, 0));
        r.addView(lh, U.lp(this, -1, -2, 0, 0, 0, 12));

        // Sandbox options
        LinearLayout sb = new LinearLayout(this);
        sb.setOrientation(LinearLayout.VERTICAL);
        sb.setPadding(U.dp(this, 8), 0, U.dp(this, 8), U.dp(this, 12));
        sb.addView(swRow("Block notifications", 0, prefs.in("notif", a.pkg),
            (bv, on) -> prefs.put("notif", a.pkg, on), U.rr(this, U.SHEET, 16)), U.lp(this, -1, -2, 0, 0, 0, 6));
        sb.addView(swRow("Force stop when hidden", 0, prefs.in("fstop", a.pkg),
            (bv, on) -> prefs.put("fstop", a.pkg, on), U.rr(this, U.SHEET, 16)), U.lp(this, -1, -2, 0, 0, 0, 6));
        TextView fs = U.tv(this, "Force stop now", 17, U.ACC);
        fs.setGravity(Gravity.CENTER);
        fs.setBackground(U.outline(this, U.ACC, 20));
        fs.setPadding(0, U.dp(this, 12), 0, U.dp(this, 12));
        fs.setOnClickListener(v -> new Thread(() -> {
            boolean ok = Shell.su("am force-stop " + a.pkg);
            runOnUiThread(() -> U.toast(this, ok ? "Stopped" : "Failed. Root access is required."));
        }).start());
        sb.addView(fs, U.lp(this, -1, -2, 0, 4, 0, 0));
        r.addView(expand("Sandbox Options", sb), U.lp(this, -1, -2, 0, 0, 0, 12));

        // Spoof settings
        LinearLayout sp = new LinearLayout(this);
        sp.setOrientation(LinearLayout.VERTICAL);
        sp.setPadding(U.dp(this, 20), 0, U.dp(this, 20), U.dp(this, 16));
        sp.addView(U.tv(this, "Display name shown in AppHideR and on the lock screen", 14, U.SUB));
        EditText et = new EditText(this);
        et.setSingleLine();
        et.setText(prefs.alias(a.pkg));
        et.setHint(a.orig);
        et.setTextColor(Color.WHITE);
        et.setHintTextColor(0xFF8A8F98);
        sp.addView(et, U.lp(this, -1, -2, 0, 4, 0, 8));
        LinearLayout br = new LinearLayout(this);
        TextView save = U.tv(this, "Save", 16, 0xFF0B1B2E);
        save.setGravity(Gravity.CENTER);
        save.setBackground(U.rr(this, U.ACC, 20));
        save.setPadding(U.dp(this, 28), U.dp(this, 10), U.dp(this, 28), U.dp(this, 10));
        save.setOnClickListener(v -> {
            String n = et.getText().toString().trim();
            prefs.setAlias(a.pkg, n);
            a.label = n.isEmpty() ? a.orig : n;
            Collections.sort(all, (x, y) -> x.label.compareToIgnoreCase(y.label));
            filter();
            U.toast(this, "Saved");
        });
        TextView rs = U.tv(this, "Reset", 16, U.ACC);
        rs.setGravity(Gravity.CENTER);
        rs.setPadding(U.dp(this, 24), U.dp(this, 10), U.dp(this, 24), U.dp(this, 10));
        rs.setOnClickListener(v -> et.setText(""));
        br.addView(save);
        br.addView(rs);
        sp.addView(br);
        r.addView(expand("Spoof Settings", sp));

        ScrollView sv = new ScrollView(this);
        sv.addView(r);
        d.setContentView(sv);
        d.show();
        d.getWindow().setLayout(-1, -2);
        d.getWindow().setGravity(Gravity.BOTTOM);
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }

    void askAccessibility() {
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Enable accessibility")
            .setMessage("To lock apps, enable the AppHideR accessibility service. It is only used to detect which app is opened.")
            .setPositiveButton("Open settings", (x, y) -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
            .setNegativeButton("Later", null).show();
    }
}

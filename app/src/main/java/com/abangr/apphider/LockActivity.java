package com.abangr.apphider;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

public class LockActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setStatusBarColor(U.BG);
        final String pkg = getIntent().getStringExtra("pkg");
        final Prefs p = new Prefs(this);
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setGravity(Gravity.CENTER);
        r.setBackgroundColor(U.BG);
        String label = pkg;
        try {
            PackageManager pm = getPackageManager();
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(pm.getApplicationIcon(pkg));
            r.addView(iv, U.lp(this, U.dp(this, 64), U.dp(this, 64), 0, 0, 0, 12));
            label = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception ignored) { }
        String al = p.alias(pkg);
        if (!al.isEmpty()) label = al;
        TextView t = U.tv(this, label, 22, Color.WHITE);
        r.addView(t, U.lp(this, -2, -2, 0, 0, 0, 16));
        AuthView v = new AuthView(this, p.lockType());
        v.setBackgroundColor(0);
        v.setTitle("Enter " + AuthView.name(p.lockType()) + " to unlock");
        v.cb = (s, view) -> {
            if (p.check(s)) { AppLockService.unlocked = pkg; finish(); }
            else { view.setTitle("Wrong, try again"); view.reset(); }
        };
        r.addView(v);
        setContentView(r);
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); recreate(); }
    @Override public void onBackPressed() {
        Intent h = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(h);
        finish();
    }
}

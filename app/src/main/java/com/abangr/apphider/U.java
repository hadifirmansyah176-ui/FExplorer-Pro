package com.abangr.apphider;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

final class U {
    static final int BG = 0xFF161B20, CARD = 0xFF2A2F38, SHEET = 0xFF1B2026, TXT = 0xFFE3E3E3,
            SUB = 0xFFC4C7C5, ACC = 0xFFA8C7FA, PILL = 0xFF3B5B7B;

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static GradientDrawable rr(Context c, int col, float tl, float tr, float br, float bl) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(col);
        float a = dp(c, tl), b = dp(c, tr), d = dp(c, br), e = dp(c, bl);
        g.setCornerRadii(new float[]{a, a, b, b, d, d, e, e});
        return g;
    }
    static GradientDrawable rr(Context c, int col, float r) { return rr(c, col, r, r, r, r); }
    static GradientDrawable outline(Context c, int stroke, float r) {
        GradientDrawable g = rr(c, 0, r);
        g.setStroke(dp(c, 1.5f), stroke);
        return g;
    }
    static TextView tv(Context c, CharSequence s, float sp, int col) {
        TextView t = new TextView(c);
        t.setText(s); t.setTextSize(sp); t.setTextColor(col);
        return t;
    }
    static ImageView icon(Context c, int res, int col, int sizeDp) {
        ImageView i = new ImageView(c);
        i.setImageResource(res); i.setColorFilter(col);
        i.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return i;
    }
    static LinearLayout.LayoutParams lp(Context c, int w, int h, float l, float t, float r, float b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
        return p;
    }
    static void toast(Context c, String s) { Toast.makeText(c, s, Toast.LENGTH_SHORT).show(); }
}

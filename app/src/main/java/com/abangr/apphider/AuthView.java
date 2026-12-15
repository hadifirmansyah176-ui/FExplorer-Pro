package com.abangr.apphider;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Enter PIN / password / pattern. Caller decides what to do with the input. */
class AuthView extends LinearLayout {
    interface Cb { void input(String s, AuthView v); }
    Cb cb;
    final String type;
    final TextView title;
    TextView dots;
    EditText et;
    PatternView pv;
    final StringBuilder buf = new StringBuilder();

    AuthView(Context c, String type) {
        super(c);
        this.type = type;
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);
        setBackgroundColor(U.SHEET);
        int p = U.dp(c, 24);
        setPadding(p, p, p, p);
        title = U.tv(c, "", 20, U.TXT);
        title.setGravity(Gravity.CENTER);
        addView(title, U.lp(c, -1, -2, 0, 0, 0, 20));
        if (type.equals("pin")) pin(c); else if (type.equals("password")) pass(c); else pat(c);
    }

    void setTitle(String s) { title.setText(s); }

    void reset() {
        buf.setLength(0);
        if (dots != null) updateDots();
        if (et != null) et.setText("");
        if (pv != null) { pv.sel.clear(); pv.invalidate(); }
    }

    void updateDots() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 4; i++) sb.append(i < buf.length() ? "● " : "○ ");
        dots.setText(sb.toString().trim());
    }

    private void pin(Context c) {
        dots = U.tv(c, "", 30, U.ACC);
        addView(dots, U.lp(c, -2, -2, 0, 0, 0, 16));
        updateDots();
        String[][] rows = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}, {"⌫", "0", ""}};
        for (String[] row : rows) {
            LinearLayout r = new LinearLayout(c);
            for (final String k : row) {
                if (k.isEmpty()) {
                    r.addView(new View(c), U.lp(c, U.dp(c, 64), U.dp(c, 64), 6, 6, 6, 6));
                    continue;
                }
                TextView t = U.tv(c, k, 24, Color.WHITE);
                t.setGravity(Gravity.CENTER);
                t.setBackground(U.rr(c, U.CARD, 32));
                t.setOnClickListener(v -> {
                    if (k.equals("⌫")) { if (buf.length() > 0) buf.setLength(buf.length() - 1); }
                    else if (buf.length() < 4) buf.append(k);
                    updateDots();
                    if (buf.length() == 4 && cb != null) cb.input(buf.toString(), this);
                });
                r.addView(t, U.lp(c, U.dp(c, 64), U.dp(c, 64), 6, 6, 6, 6));
            }
            addView(r);
        }
    }

    private void pass(Context c) {
        et = new EditText(c);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        et.setTextColor(Color.WHITE);
        et.setHint("Password");
        et.setHintTextColor(U.SUB);
        addView(et, U.lp(c, U.dp(c, 260), -2, 0, 0, 0, 12));
        Button b = new Button(c);
        b.setText("OK");
        b.setOnClickListener(v -> {
            String s = et.getText().toString();
            if (s.length() < 4) U.toast(c, "Minimum 4 characters");
            else if (cb != null) cb.input(s, this);
        });
        addView(b);
    }

    private void pat(Context c) {
        pv = new PatternView(c);
        pv.done = s -> { if (cb != null) cb.input(s, this); };
        addView(pv);
    }

    static String name(String type) {
        return type.equals("pin") ? "PIN" : type.equals("password") ? "password" : "pattern";
    }

    static Dialog show(Activity a, AuthView v, Runnable cancel) {
        Dialog d = new Dialog(a, android.R.style.Theme_Material_Dialog_NoActionBar);
        d.setContentView(v);
        if (cancel != null) d.setOnCancelListener(x -> cancel.run());
        d.show();
        d.getWindow().setLayout(-1, -2);
        return d;
    }

    /** Set a new secret of this type (asks twice). */
    static void setNew(Activity a, Prefs p, String type, Runnable done, Runnable cancel) {
        final String[] first = new String[1];
        AuthView v = new AuthView(a, type);
        v.setTitle("Enter new " + name(type));
        Dialog d = show(a, v, cancel);
        v.cb = (s, view) -> {
            if (first[0] == null) {
                first[0] = s;
                view.setTitle("Confirm " + name(type));
                view.reset();
            } else if (first[0].equals(s)) {
                p.setSecret(type, s);
                d.dismiss();
                if (done != null) done.run();
            } else {
                first[0] = null;
                view.setTitle("Did not match. Enter new " + name(type));
                view.reset();
            }
        };
    }

    /** Verify current secret. */
    static void verify(Activity a, Prefs p, Runnable ok, Runnable cancel) {
        AuthView v = new AuthView(a, p.lockType());
        v.setTitle("Enter current " + name(p.lockType()));
        Dialog d = show(a, v, cancel);
        v.cb = (s, view) -> {
            if (p.check(s)) { d.dismiss(); ok.run(); }
            else { view.setTitle("Wrong. Try again"); view.reset(); }
        };
    }
}

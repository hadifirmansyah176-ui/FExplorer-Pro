package com.abangr.apphider;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

class PatternView extends View {
    interface Done { void done(String s); }
    Done done;
    final List<Integer> sel = new ArrayList<>();
    float fx, fy;
    boolean down;
    final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);

    PatternView(Context c) {
        super(c);
        line.setColor(U.ACC);
        line.setStrokeWidth(U.dp(c, 4));
        line.setStrokeCap(Paint.Cap.ROUND);
    }
    @Override protected void onMeasure(int w, int h) {
        int s = U.dp(getContext(), 280);
        setMeasuredDimension(s, s);
    }
    float px(int i) { return (i % 3 + 0.5f) * getWidth() / 3f; }
    float py(int i) { return (i / 3 + 0.5f) * getHeight() / 3f; }

    @Override protected void onDraw(Canvas c) {
        for (int i = 1; i < sel.size(); i++)
            c.drawLine(px(sel.get(i - 1)), py(sel.get(i - 1)), px(sel.get(i)), py(sel.get(i)), line);
        if (down && !sel.isEmpty()) {
            int l = sel.get(sel.size() - 1);
            c.drawLine(px(l), py(l), fx, fy, line);
        }
        for (int i = 0; i < 9; i++) {
            boolean on = sel.contains(i);
            dot.setColor(on ? U.ACC : U.SUB);
            c.drawCircle(px(i), py(i), U.dp(getContext(), on ? 10 : 6), dot);
        }
    }
    void add(MotionEvent e) {
        fx = e.getX(); fy = e.getY();
        for (int i = 0; i < 9; i++)
            if (!sel.contains(i) && Math.hypot(fx - px(i), fy - py(i)) < getWidth() / 8f) sel.add(i);
        invalidate();
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getAction()) {
            case MotionEvent.ACTION_DOWN: sel.clear(); down = true; add(e); break;
            case MotionEvent.ACTION_MOVE: add(e); break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                down = false;
                if (sel.size() >= 4 && done != null) {
                    StringBuilder sb = new StringBuilder();
                    for (int i : sel) sb.append(i);
                    sel.clear();
                    done.done(sb.toString());
                } else if (!sel.isEmpty()) {
                    U.toast(getContext(), "Connect at least 4 dots");
                }
                sel.clear();
                invalidate();
                break;
        }
        return true;
    }
}

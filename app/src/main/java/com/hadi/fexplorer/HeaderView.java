package com.hadi.fexplorer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.telephony.PhoneStateListener;
import android.telephony.SignalStrength;
import android.telephony.TelephonyManager;
import android.util.AttributeSet;
import android.view.View;

/**
 * Header bergambar FExplorer Pro. Batang di kiri = kekuatan sinyal HP,
 * batang di kanan = level baterai. Keduanya digambar langsung (bukan bagian gambar).
 */
public class HeaderView extends View {

    // Ukuran gambar asli tempat koordinat batang diukur
    private static final float BW = 1968f, BH = 480f;

    // x0, y0, x1, y1 (indeks 0 = batang paling atas / terpanjang)
    private static final float[][] SIG = {
            {27, 12, 131, 43}, {27, 55, 120, 85}, {27, 98, 110, 128}, {27, 140, 99, 171},
            {27, 183, 88, 213}, {27, 226, 79, 256}, {27, 268, 67, 299}};
    private static final float[][] BAT = {
            {1820, 12, 1924, 43}, {1831, 55, 1924, 85}, {1841, 98, 1924, 128}, {1852, 140, 1924, 171},
            {1863, 183, 1924, 213}, {1873, 226, 1924, 256}, {1884, 268, 1924, 299}};
    private static final int TOTAL = 7;

    private final Bitmap bmp;
    private final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint on = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint off = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private final Rect dst = new Rect();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private int sigBars = 0;
    private int batBars = TOTAL;
    private boolean charging = false;
    private boolean blink = true;

    private TelephonyManager tm;
    private PhoneStateListener phoneListener;
    /** true jika sistem meminta izin READ_PHONE_STATE untuk membaca sinyal */
    public boolean needsPhonePermission = false;

    public HeaderView(Context c) {
        this(c, null);
    }

    public HeaderView(Context c, AttributeSet a) {
        super(c, a);
        bmp = BitmapFactory.decodeResource(c.getResources(), R.drawable.header_fexplorer);
        on.setColor(Color.WHITE);
        off.setColor(Color.argb(55, 255, 255, 255));
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        if (w <= 0) w = bmp.getWidth();
        setMeasuredDimension(w, Math.round(w * BH / BW));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        dst.set(0, 0, getWidth(), getHeight());
        canvas.drawBitmap(bmp, null, dst, bmpPaint);
        float s = getWidth() / BW;
        canvas.save();
        canvas.scale(s, s);
        drawBars(canvas, SIG, sigBars, false);
        drawBars(canvas, BAT, batBars, charging);
        canvas.restore();
    }

    /** Batang terisi dari bawah ke atas. */
    private void drawBars(Canvas canvas, float[][] bars, int count, boolean blinkNext) {
        for (int i = 0; i < TOTAL; i++) {
            boolean active = i >= TOTAL - count;
            if (!active && blinkNext && blink && i == TOTAL - count - 1) active = true;
            float[] b = bars[i];
            rf.set(b[0], b[1], b[2], b[3]);
            float r = (b[3] - b[1]) / 2f;
            canvas.drawRoundRect(rf, r, r, active ? on : off);
        }
    }

    // ---------------- baterai ----------------

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            readBattery(i);
        }
    };

    private final Runnable blinker = new Runnable() {
        @Override
        public void run() {
            blink = !blink;
            invalidate();
            if (charging) handler.postDelayed(this, 600);
        }
    };

    private void readBattery(Intent i) {
        int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        if (level >= 0 && scale > 0) {
            float pct = level * 100f / scale;
            batBars = pct <= 0 ? 0 : (int) Math.ceil(pct * TOTAL / 100f);
            if (batBars > TOTAL) batBars = TOTAL;
        }
        boolean nowCharging = status == BatteryManager.BATTERY_STATUS_CHARGING;
        if (nowCharging != charging) {
            charging = nowCharging;
            handler.removeCallbacks(blinker);
            blink = true;
            if (charging) handler.postDelayed(blinker, 600);
        }
        invalidate();
    }

    // ---------------- sinyal ----------------

    /** Dipanggil ulang setelah izin READ_PHONE_STATE diberikan. */
    public void startPhone() {
        stopPhone();
        try {
            tm = (TelephonyManager) getContext().getSystemService(Context.TELEPHONY_SERVICE);
            if (tm == null) return;
            phoneListener = new PhoneStateListener() {
                @Override
                public void onSignalStrengthsChanged(SignalStrength s) {
                    setSignalLevel(levelOf(s));
                }
            };
            tm.listen(phoneListener, PhoneStateListener.LISTEN_SIGNAL_STRENGTHS);
            needsPhonePermission = false;
        } catch (SecurityException e) {
            needsPhonePermission = true;
            phoneListener = null;
        } catch (Exception e) {
            phoneListener = null;
        }
    }

    private void stopPhone() {
        try {
            if (tm != null && phoneListener != null) {
                tm.listen(phoneListener, PhoneStateListener.LISTEN_NONE);
            }
        } catch (Exception ignored) {
        }
        phoneListener = null;
    }

    /** level 0..4 -> jumlah batang 0..7 */
    private void setSignalLevel(int level) {
        sigBars = level <= 0 ? 0 : Math.min(TOTAL, (int) Math.ceil(level * TOTAL / 4f));
        invalidate();
    }

    private static int levelOf(SignalStrength s) {
        if (Build.VERSION.SDK_INT >= 23) return s.getLevel();
        int asu = s.getGsmSignalStrength();
        if (asu == 99 || asu <= 2) return 0;
        if (asu >= 12) return 4;
        if (asu >= 8) return 3;
        if (asu >= 5) return 2;
        return 1;
    }

    // ---------------- siklus hidup ----------------

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Intent sticky = getContext().registerReceiver(batteryReceiver,
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (sticky != null) readBattery(sticky);
        startPhone();
    }

    @Override
    protected void onDetachedFromWindow() {
        try {
            getContext().unregisterReceiver(batteryReceiver);
        } catch (Exception ignored) {
        }
        handler.removeCallbacks(blinker);
        stopPhone();
        super.onDetachedFromWindow();
    }
}

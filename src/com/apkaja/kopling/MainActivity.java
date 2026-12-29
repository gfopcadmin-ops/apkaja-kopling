package com.apkaja.kopling;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/**
 * Simulasi Kopling - APK Aja (com.apkaja.kopling)
 * Game nyetir mobil manual 2D offline: kopling, gas, rem, persneling N-1-5, starter.
 * 4 level: jalan datar, tanjakan 6 derajat, macet merangkak (maks 15 km/jam), malam hari.
 * Tanpa iklan, tanpa izin, tanpa internet.
 */
public class MainActivity extends Activity {

    private static final int BG = 0xFF0E1116;
    private static final int CARD = 0xFF1A2029;
    private static final int ACCENT = 0xFFFF8A2B;
    private static final int GOLD = 0xFFFFD166;
    private static final int TEXT = 0xFFF5F7FA;
    private static final int MUTED = 0xFF9AA7B5;
    private static final int DARK = 0xFF1B1206;
    private static final int PEDAL = 0xFF2A323E;
    private static final int RED = 0xFFE5484D;
    private static final int GREEN = 0xFF3DD68C;
    private static final int BLUE = 0xFF4C9AFF;

    private static final String[] LV_NAME = {"Start di Jalan Datar", "Tanjakan 6\u00B0", "Macet Merangkak", "Malam Hari"};
    private static final String[] LV_SHORT = {"1 Datar", "2 Tanjakan", "3 Macet", "4 Malam"};
    private static final String[] LV_DESC = {
            "Tempuh 80 m. Tekan STARTER \u2192 tahan KOPLING \u2192 pilih gigi 1 \u2192 tahan GAS \u2192 lepas kopling.",
            "Tempuh 60 m di tanjakan 6\u00B0. Mobil bisa mundur kalau gas kurang \u2014 tahan gas lebih dalam.",
            "Macet! Tempuh 40 m tanpa melebihi 15 km/jam dan jangan sampai mesin mati. Gas sedikit-sedikit.",
            "Malam hari: tempuh 180 m dalam 30 detik. Naikkan gigi 2\u20133 supaya tidak mentok rpm.",
    };
    private static final double[] LV_SLOPE = {0.0, 6.0, 0.0, 0.0};
    private static final double[] LV_DIST = {80.0, 60.0, 40.0, 180.0};
    private static final double[] LV_LIMIT = {45.0, 50.0, 60.0, 30.0};
    private static final double[] LV_MAXSPEED = {0.0, 0.0, 15.0, 0.0};
    private static final boolean[] LV_NIGHT = {false, false, false, true};

    private SharedPreferences prefs;
    private int levelIdx = 0;
    private final KoplingLogic car = new KoplingLogic();
    private final boolean[] pedal = new boolean[3]; // 0 kopling, 1 rem, 2 gas
    private boolean dialogShown = false;

    private TextView tvDesc;
    private TextView[] chipBtns = new TextView[4];
    private TextView[] gearBtns = new TextView[6];
    private GameView gameView;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private long lastTick = 0L;
    private boolean loopOn = false;

    private final Runnable loop = new Runnable() {
        public void run() {
            tick();
            if (loopOn) handler.postDelayed(this, 33);
        }
    };

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private GradientDrawable round(int fill, int stroke, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(fill);
        g.setCornerRadius(dp(r));
        if (stroke != 0) g.setStroke(dp(1.2f), stroke);
        return g;
    }

    private TextView label(String s, int color, float size, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(color);
        t.setTextSize(size);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("kopling", MODE_PRIVATE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(10), dp(12), dp(10), dp(8));

        // Judul
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = label("Simulasi Kopling", GOLD, 19, true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        titleRow.addView(title, tlp);
        TextView badge = label("OFFLINE \u2022 TANPA IKLAN", MUTED, 10, true);
        titleRow.addView(badge);
        root.addView(titleRow);

        // Pilihan level
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(8);
        root.addView(chips, clp);
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            TextView c = label(LV_SHORT[i], TEXT, 12, true);
            c.setGravity(Gravity.CENTER);
            c.setPadding(dp(2), dp(8), dp(2), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (i > 0) lp.leftMargin = dp(5);
            chips.addView(c, lp);
            c.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { pilihLevel(idx); }
            });
            chipBtns[i] = c;
        }

        tvDesc = label(LV_DESC[0], MUTED, 11.5f, false);
        tvDesc.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = dp(6);
        root.addView(tvDesc, dlp);

        // Kanvas game
        gameView = new GameView();
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        glp.topMargin = dp(6);
        root.addView(gameView, glp);

        // Baris gigi + starter
        LinearLayout gearRow = new LinearLayout(this);
        gearRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams grlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        grlp.topMargin = dp(8);
        root.addView(gearRow, grlp);
        for (int i = 0; i < 6; i++) {
            final int g = i;
            TextView gb = label(KoplingLogic.GEAR_NAME[i], TEXT, 17, true);
            gb.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), 1);
            lp.rightMargin = dp(5);
            gearRow.addView(gb, lp);
            gb.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { setGear(g); }
            });
            gearBtns[i] = gb;
        }
        TextView starter = label("STARTER", DARK, 13, true);
        starter.setGravity(Gravity.CENTER);
        starter.setBackground(round(GOLD, 0, 12));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, dp(48), 1.45f);
        gearRow.addView(starter, slp);
        starter.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (!car.running) {
                    if (car.starter()) {
                        dialogShown = false;
                    }
                }
            }
        });

        // Baris pedal
        LinearLayout pedalRow = new LinearLayout(this);
        pedalRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams prlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        prlp.topMargin = dp(7);
        root.addView(pedalRow, prlp);
        String[] pnames = {"KOPLING", "REM", "GAS"};
        int[] pcolors = {0xFF3D5AFE, RED, GREEN};
        for (int i = 0; i < 3; i++) {
            final int pi = i;
            TextView pb = label(pnames[i], Color.WHITE, 16, true);
            pb.setGravity(Gravity.CENTER);
            pb.setBackground(round(pcolors[i], 0, 16));
            pb.setAlpha(0.82f);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(68), (i == 2) ? 1.25f : 1f);
            lp.rightMargin = i < 2 ? dp(6) : 0;
            pedalRow.addView(pb, lp);
            pb.setOnTouchListener(new View.OnTouchListener() {
                public boolean onTouch(View v, MotionEvent e) {
                    int a = e.getActionMasked();
                    if (a == MotionEvent.ACTION_DOWN) {
                        pedal[pi] = true; v.setAlpha(1f); return true;
                    } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                        pedal[pi] = false; v.setAlpha(0.82f); return true;
                    }
                    return true;
                }
            });
        }

        TextView footer = label("APK Aja \u2022 apkaja.com \u2022 v1.0.0", 0xFF55616F, 10, false);
        footer.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.topMargin = dp(6);
        root.addView(footer, flp);

        setContentView(root);
        pilihLevel(0);
        loopOn = true;
        lastTick = System.nanoTime();
        handler.post(loop);
    }

    @Override
    protected void onPause() { super.onPause(); pedal[0] = pedal[1] = pedal[2] = false; }
    @Override
    protected void onDestroy() { loopOn = false; handler.removeCallbacks(loop); super.onDestroy(); }

    private void pilihLevel(int i) {
        levelIdx = i;
        car.reset();
        dialogShown = false;
        pedal[0] = pedal[1] = pedal[2] = false;
        tvDesc.setText(LV_DESC[i]);
        for (int k = 0; k < 4; k++) {
            chipBtns[k].setBackground(round(k == i ? ACCENT : CARD, 0, 11));
            chipBtns[k].setTextColor(k == i ? DARK : MUTED);
        }
        refreshGearBtns();
        gameView.invalidate();
    }

    private void setGear(int g) {
        if (car.finished || car.failed) return;
        car.setGear(g);
        refreshGearBtns();
    }

    private void refreshGearBtns() {
        for (int k = 0; k < 6; k++) {
            boolean sel = (k == car.gear);
            gearBtns[k].setBackground(round(sel ? GOLD : CARD, sel ? 0 : 0xFF39434F, 11));
            gearBtns[k].setTextColor(sel ? DARK : TEXT);
        }
    }

    private int bestScore(int lv) { return prefs.getInt("best_" + lv, 0); }
    private String bestNote(int lv) {
        int b = bestScore(lv);
        return b > 0 ? "Rekor: skor " + b : "Belum ada rekor";
    }

    private void tick() {
        long now = System.nanoTime();
        double dt = (now - lastTick) / 1e9;
        lastTick = now;
        if (dt > 0.09) dt = 0.09;
        if (dt < 0.005) dt = 0.005;

        if (!car.finished && !car.failed) {
            car.update(dt, pedal[2] ? 1.0 : 0.0, pedal[1], pedal[0], LV_SLOPE[levelIdx]);
            double maxSp = LV_MAXSPEED[levelIdx];
            if (maxSp > 0 && car.speed > maxSp + 0.2) {
                gagal("Terlalu cepat! Batas level ini " + (int) maxSp + " km/jam.");
            } else if (car.distance >= LV_DIST[levelIdx]) {
                selesai();
            } else if (car.time > LV_LIMIT[levelIdx]) {
                gagal("Waktu habis (" + (int) LV_LIMIT[levelIdx] + " detik).");
            }
        }
        gameView.invalidate();
    }

    private void selesai() {
        car.finished = true;
        int sc = KoplingLogic.score(car.time, car.stalls);
        int best = bestScore(levelIdx);
        boolean record = sc > best;
        if (record) prefs.edit().putInt("best_" + levelIdx, sc).apply();
        if (dialogShown) return;
        dialogShown = true;
        String msg = "Jarak " + (int) LV_DIST[levelIdx] + " m tercapai dalam " + fmt1(car.time) + " detik.\n"
                + "Mesin mati: " + car.stalls + " kali\n"
                + "Skor: " + sc + (record ? "  (REKOR BARU!)" : "  (rekor " + best + ")");
        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle("Level " + (levelIdx + 1) + " selesai!")
                .setMessage(msg)
                .setCancelable(false)
                .setNegativeButton("Ulangi", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { pilihLevel(levelIdx); }
                });
        if (levelIdx < 3) {
            b.setPositiveButton("Level Berikutnya", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) { pilihLevel(levelIdx + 1); }
            });
        } else {
            b.setPositiveButton("Main Lagi", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) { pilihLevel(0); }
            });
        }
        b.show();
    }

    private void gagal(String why) {
        car.failed = true;
        if (dialogShown) return;
        dialogShown = true;
        new AlertDialog.Builder(this)
                .setTitle("Belum berhasil")
                .setMessage(why + "\n\nJarak: " + fmt1(car.distance) + " / " + (int) LV_DIST[levelIdx] + " m \u2022 Mesin mati: " + car.stalls + " kali")
                .setCancelable(false)
                .setPositiveButton("Ulangi", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { pilihLevel(levelIdx); }
                })
                .setNegativeButton("Pilih Level", null)
                .show();
    }

    private static String fmt1(double v) { return String.format(Locale.US, "%.1f", v); }

    // ======================= Kanvas game =======================

    private class GameView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF rf = new RectF();

        GameView() {
            super(MainActivity.this);
            txt.setTypeface(Typeface.DEFAULT_BOLD);
        }

        private void text(Canvas c, String s, float x, float y, float size, int color, Paint.Align align) {
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            p.setTextSize(size);
            p.setTextAlign(align);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            c.drawText(s, x, y, p);
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float d = getResources().getDisplayMetrics().density;
            boolean night = LV_NIGHT[levelIdx];
            float horizon = h * 0.60f;

            // ---- langit ----
            int skyTop = night ? 0xFF070B1C : 0xFF3E8FD0;
            int skyBot = night ? 0xFF1A2450 : 0xFFFCE9B8;
            p.setShader(new LinearGradient(0, 0, 0, horizon, skyTop, skyBot, Shader.TileMode.CLAMP));
            p.setStyle(Paint.Style.FILL);
            c.drawRect(0, 0, w, horizon, p);
            p.setShader(null);

            if (night) {
                for (int i = 0; i < 34; i++) {
                    float sx = ((i * 73) % 100) / 100f * w;
                    float sy = ((i * 37) % 55) / 100f * horizon;
                    p.setColor(i % 3 == 0 ? 0xCCFFFFFF : 0x66FFFFFF);
                    c.drawCircle(sx, sy, (i % 4 == 0 ? 1.6f : 1.0f) * d, p);
                }
                p.setColor(0xFFF6E7A8);
                c.drawCircle(w * 0.80f, horizon * 0.24f, 19 * d, p);
                p.setColor(0xFF1A2450);
                c.drawCircle(w * 0.80f + 8 * d, horizon * 0.24f - 4 * d, 15 * d, p);
            } else {
                p.setColor(0xFFFFE08A);
                c.drawCircle(w * 0.82f, horizon * 0.22f, 18 * d, p);
            }

            // ---- bukit ----
            p.setColor(night ? 0xFF0C1B1E : 0xFF2E6B4F);
            path.reset();
            path.moveTo(0, horizon);
            path.lineTo(w * 0.16f, horizon - h * 0.14f);
            path.lineTo(w * 0.34f, horizon);
            path.close();
            c.drawPath(path, p);
            p.setColor(night ? 0xFF10262A : 0xFF3C8462);
            path.reset();
            path.moveTo(w * 0.45f, horizon);
            path.lineTo(w * 0.68f, horizon - h * 0.17f);
            path.lineTo(w * 0.95f, horizon);
            path.close();
            c.drawPath(path, p);

            // ---- jalan + mobil (diputar sesuai kemiringan) ----
            float px = w * 0.36f;
            float py = h * 0.86f;
            c.save();
            c.translate(px, py);
            c.rotate((float) -LV_SLOPE[levelIdx]);
            // badan jalan
            p.setColor(night ? 0xFF111318 : 0xFF2B3039);
            c.drawRect(-w * 2, 0, w * 2, h, p);
            // garis tepi
            p.setColor(night ? 0xFF2A2F38 : 0xFF4A5260);
            c.drawRect(-w * 2, 0, w * 2, 2.5f * d, p);
            // marka putus-putus bergerak sesuai jarak
            float dash = 34 * d, gap = 30 * d;
            float shift = (float) ((car.distance * 46.0) % (dash + gap));
            p.setColor(night ? 0xFFC9B458 : 0xFFE9C46A);
            for (float x = -w * 2 - shift; x < w * 2; x += dash + gap) {
                c.drawRect(x, 16 * d, x + dash, 19 * d, p);
            }

            // bayangan mobil
            p.setColor(0x55000000);
            c.drawOval(new RectF(-70 * d, -4 * d, 70 * d, 8 * d), p);

            // ---- mobil (menghadap kanan) ----
            float bounce = (float) Math.sin(car.time * 14.0) * (float) Math.min(1.2, Math.abs(car.speed) / 40.0) * d;
            c.save();
            c.translate(0, bounce);
            // bodi
            p.setColor(0xFFE5484D);
            rf.set(-62 * d, -36 * d, 62 * d, -8 * d);
            c.drawRoundRect(rf, 10 * d, 10 * d, p);
            // kabin
            path.reset();
            path.moveTo(-30 * d, -36 * d);
            path.lineTo(-16 * d, -58 * d);
            path.lineTo(22 * d, -58 * d);
            path.lineTo(42 * d, -36 * d);
            path.close();
            p.setColor(0xFFC93A3F);
            c.drawPath(path, p);
            // kaca
            path.reset();
            path.moveTo(-22 * d, -38 * d);
            path.lineTo(-12 * d, -54 * d);
            path.lineTo(8 * d, -54 * d);
            path.lineTo(8 * d, -38 * d);
            path.close();
            p.setColor(night ? 0xFF33507A : 0xFFBFE6F5);
            c.drawPath(path, p);
            path.reset();
            path.moveTo(12 * d, -38 * d);
            path.lineTo(12 * d, -54 * d);
            path.lineTo(20 * d, -54 * d);
            path.lineTo(34 * d, -38 * d);
            path.close();
            c.drawPath(path, p);
            // garis pintu
            p.setColor(0xFF9E2B30);
            p.setStrokeWidth(1.6f * d);
            c.drawLine(10 * d, -36 * d, 10 * d, -10 * d, p);
            // lampu depan
            p.setColor(0xFFFFE08A);
            c.drawRoundRect(new RectF(56 * d, -30 * d, 63 * d, -22 * d), 2 * d, 2 * d, p);
            // lampu belakang
            p.setColor(0xFFFF5A5A);
            c.drawRoundRect(new RectF(-63 * d, -30 * d, -57 * d, -22 * d), 2 * d, 2 * d, p);
            if (night) {
                // sorot lampu depan
                path.reset();
                path.moveTo(62 * d, -28 * d);
                path.lineTo(210 * d, -6 * d);
                path.lineTo(210 * d, 34 * d);
                path.lineTo(62 * d, -22 * d);
                path.close();
                p.setColor(0x33FFE08A);
                c.drawPath(path, p);
            }

            // roda
            float angle = (float) (car.distance * 220.0) % 360f;
            float[] wx = {-36 * d, 40 * d};
            for (float x : wx) {
                p.setColor(0xFF101216);
                c.drawCircle(x, -4 * d, 16 * d, p);
                p.setColor(0xFFC8CDD6);
                c.drawCircle(x, -4 * d, 9 * d, p);
                p.setColor(0xFF5A6270);
                c.save();
                c.rotate(angle, x, -4 * d);
                c.drawRect(x - 1.5f * d, -13 * d, x + 1.5f * d, 5 * d, p);
                c.drawRect(x - 9 * d, -5.5f * d, x + 9 * d, -2.5f * d, p);
                c.restore();
            }
            // pengendara (siluet sederhana)
            p.setColor(0xFF2B2F36);
            c.drawCircle(4 * d, -50 * d, 7 * d, p);
            c.drawRoundRect(new RectF(-4 * d, -45 * d, 12 * d, -34 * d), 4 * d, 4 * d, p);
            c.restore();

            // asap knalpot ketika kopling selip / mesin mati
            if (car.slip > 0.5 && car.running) {
                p.setColor(0x55CCCCCC);
                for (int i = 0; i < 3; i++) {
                    float age = (float) ((car.time * 2.5 + i * 0.33) % 1.0);
                    c.drawCircle(-68 * d - age * 34 * d, -16 * d - age * 22 * d, (4 + age * 10) * d, p);
                }
            }
            c.restore();

            // ================= HUD =================
            float pad = 12 * d;
            // level + waktu
            text(c, "LEVEL " + (levelIdx + 1) + " \u2022 " + LV_NAME[levelIdx].toUpperCase(Locale.US), pad, pad + 14 * d, 11.5f * d, Color.WHITE, Paint.Align.LEFT);
            String limitS = LV_MAXSPEED[levelIdx] > 0 ? "maks " + (int) LV_MAXSPEED[levelIdx] + " km/j" : "batas " + (int) LV_LIMIT[levelIdx] + " dtk";
            int timeCol = car.time > LV_LIMIT[levelIdx] * 0.8 ? 0xFFFF6B6B : Color.WHITE;
            text(c, fmt1(car.time) + " dtk \u2022 " + limitS, w - pad, pad + 14 * d, 11.5f * d, timeCol, Paint.Align.RIGHT);

            // bilah progres jarak
            float barY = pad + 24 * d, barH = 7 * d;
            p.setColor(0x55FFFFFF);
            c.drawRoundRect(new RectF(pad, barY, w - pad, barY + barH), barH / 2, barH / 2, p);
            float frac = (float) Math.min(1.0, car.distance / LV_DIST[levelIdx]);
            p.setColor(frac >= 1.0 ? GREEN : ACCENT);
            if (frac > 0.001f) c.drawRoundRect(new RectF(pad, barY, pad + (w - 2 * pad) * frac, barY + barH), barH / 2, barH / 2, p);
            text(c, "Jarak " + fmt1(car.distance) + " / " + (int) LV_DIST[levelIdx] + " m  \u2022  " + bestNote(levelIdx), pad, barY + 21 * d, 10.5f * d, 0xFFFFFFFF, Paint.Align.LEFT);

            // kecepatan besar
            float spX = pad, spY = h * 0.47f;
            text(c, String.format(Locale.US, "%.0f", Math.abs(car.speed)), spX, spY, 52 * d, car.speed < -0.5 ? 0xFFFF6B6B : Color.WHITE, Paint.Align.LEFT);
            text(c, "km/jam" + (car.speed < -0.5 ? " (MUNDUR!)" : ""), spX + 2 * d, spY + 17 * d, 11.5f * d, car.speed < -0.5 ? 0xFFFF6B6B : 0xFFE6ECF2, Paint.Align.LEFT);

            // kotak gigi
            float gbX = spX + 118 * d, gbY = spY - 44 * d, gbS = 40 * d;
            p.setShader(null);
            p.setColor(car.gear == 0 ? 0xCC1A2029 : 0xCCFFD166);
            c.drawRoundRect(new RectF(gbX, gbY, gbX + gbS, gbY + gbS), 9 * d, 9 * d, p);
            text(c, KoplingLogic.GEAR_NAME[car.gear], gbX + gbS / 2, gbY + 29 * d, 24 * d, car.gear == 0 ? Color.WHITE : 0xFF1B1206, Paint.Align.CENTER);
            text(c, "GIGI", gbX + gbS / 2, gbY + gbS + 12 * d, 9.5f * d, 0xFFE6ECF2, Paint.Align.CENTER);

            // status kopling
            String st = car.clutchPedal ? "KOPLING DITEKAN (bebas)" : (car.gear == 0 ? "NETRAL" : (car.slip > 0.5 ? "KOPLING SELIP" : "KOPLING MENYAMBUNG"));
            int stc = car.clutchPedal ? 0xFF8FB4FF : (car.gear == 0 ? 0xFFE6ECF2 : (car.slip > 0.5 ? 0xFFFFD166 : 0xFF9BE8C0));
            text(c, st, gbX - 2 * d, gbY + gbS + 27 * d, 9.5f * d, stc, Paint.Align.LEFT);

            // pengukur rpm (kanan bawah, di atas jalan)
            drawRpmGauge(c, w - pad - 58 * d, h * 0.44f, 54 * d, d);

            // pesan
            if (car.message != null && car.message.length() > 0) {
                p.setShader(null);
                float tw = p.measureText(car.message);
                p.setTextSize(12.5f * d);
                p.setTypeface(Typeface.DEFAULT_BOLD);
                tw = p.measureText(car.message);
                float bx = w / 2 - tw / 2 - 12 * d, by = h * 0.61f;
                p.setColor(car.messageLevel == 2 ? 0xE6C62828 : (car.messageLevel == 3 ? 0xE61B7A4B : 0xE61A2029));
                c.drawRoundRect(new RectF(bx, by - 20 * d, bx + tw + 24 * d, by + 10 * d), 9 * d, 9 * d, p);
                text(c, car.message, w / 2, by - 4 * d, 12.5f * d, Color.WHITE, Paint.Align.CENTER);
            }

            // petunjuk awal
            if (!car.running && car.stalls == 0 && car.time == 0) {
                p.setShader(null);
                p.setColor(0xCC0E1116);
                c.drawRoundRect(new RectF(pad, h * 0.60f, w - pad, h * 0.60f + 46 * d), 10 * d, 10 * d, p);
                text(c, "Cara mulai: STARTER \u2192 tahan KOPLING \u2192 pilih 1", w / 2, h * 0.60f + 18 * d, 11f * d, 0xFFFFD166, Paint.Align.CENTER);
                text(c, "\u2192 tahan GAS \u2192 lepas KOPLING", w / 2, h * 0.60f + 36 * d, 11f * d, 0xFFE6ECF2, Paint.Align.CENTER);
            }
            // indikator mesin mati
            if (!car.running && car.stalls > 0 && !car.finished && !car.failed) {
                boolean blink = ((System.currentTimeMillis() / 400) % 2) == 0;
                if (blink) {
                    p.setShader(null);
                    p.setColor(0xCCB3261E);
                    c.drawRoundRect(new RectF(w / 2 - 74 * d, h * 0.60f, w / 2 + 74 * d, h * 0.60f + 32 * d), 10 * d, 10 * d, p);
                    text(c, "MESIN MATI", w / 2, h * 0.60f + 21 * d, 14 * d, Color.WHITE, Paint.Align.CENTER);
                }
            }
            // status rem
            if (pedal[1]) {
                text(c, "REM", w / 2, h - 8 * d, 12 * d, 0xFFFF6B6B, Paint.Align.CENTER);
            }
        }

        private void drawRpmGauge(Canvas c, float cx, float cy, float r, float d) {
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xCC0E1116);
            c.drawCircle(cx, cy, r, p);
            // busur 150..390 derajat (240 derajat)
            rf.set(cx - r + 8 * d, cy - r + 8 * d, cx + r - 8 * d, cy + r - 8 * d);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(7 * d);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(0xFF2E3947);
            c.drawArc(rf, 150, 240, false, p);
            // zona merah 5500..6200
            p.setColor(0xFFE5484D);
            c.drawArc(rf, 150 + 240 * 5500f / 6200f, 240 * 700f / 6200f, false, p);
            // busur terisi
            p.setColor(car.overRev ? 0xFFE5484D : (car.rpm > 4800 ? 0xFFFF8A2B : 0xFF3DD68C));
            float sweep = (float) Math.min(1.0, car.rpm / KoplingLogic.MAX_RPM) * 240f;
            if (sweep > 0.5f) c.drawArc(rf, 150, sweep, false, p);
            // jarum
            double ang = Math.toRadians(150 + 240 * Math.min(1.0, car.rpm / KoplingLogic.MAX_RPM));
            float nx = cx + (float) Math.cos(ang) * (r - 22 * d);
            float ny = cy + (float) Math.sin(ang) * (r - 22 * d);
            p.setColor(Color.WHITE);
            p.setStrokeWidth(2.6f * d);
            c.drawLine(cx, cy, nx, ny, p);
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(cx, cy, 4.5f * d, p);
            // teks
            text(c, String.format(Locale.US, "%.0f", car.rpm), cx, cy + 22 * d, 13 * d, Color.WHITE, Paint.Align.CENTER);
            text(c, "rpm", cx, cy + 34 * d, 9 * d, 0xFF9AA7B5, Paint.Align.CENTER);
        }
    }
}
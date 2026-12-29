package com.apkaja.kopling;

/**
 * Fisika sederhana mobil manual untuk Simulasi Kopling (murni Java, tanpa Android).
 * Semua kecepatan dalam km/jam, putaran mesin rpm, waktu detik, jarak meter.
 */
public class KoplingLogic {

    public static final double IDLE_RPM = 850.0;
    public static final double MAX_RPM = 6200.0;
    public static final double STALL_RPM = 550.0;
    public static final double RPM_PER_KMH_PER_RATIO = 30.0;
    /** indeks 0 = N, 1..5 = gigi */
    public static final double[] RATIO = {0.0, 3.8, 2.2, 1.5, 1.05, 0.8};
    public static final String[] GEAR_NAME = {"N", "1", "2", "3", "4", "5"};

    // ---- state ----
    public double rpm = 0.0;
    public double speed = 0.0;      // km/jam, negatif = mundur
    public double distance = 0.0;   // meter (hanya maju)
    public double time = 0.0;       // detik sejak level dimulai
    public int gear = 0;            // 0 = N, 1..5
    public boolean running = false;
    public int stalls = 0;
    public double throttle = 0.0;   // 0..1 (nilai terakhir, untuk tampilan)
    public double brake = 0.0;
    public boolean clutchPedal = false;
    public double slip = 0.0;       // 0 = kopling menyambung penuh, 1 = selip penuh
    public boolean overRev = false;
    public String message = "";
    public int messageLevel = 0;    // 1 info, 2 warning, 3 sukses
    public double messageT = 0.0;
    public boolean finished = false;
    public boolean failed = false;

    public void reset() {
        rpm = 0.0; speed = 0.0; distance = 0.0; time = 0.0; gear = 0;
        running = false; stalls = 0; throttle = 0.0; brake = 0.0; clutchPedal = false;
        slip = 0.0; overRev = false; message = ""; messageLevel = 0; messageT = 0.0;
        finished = false; failed = false;
    }

    public void say(String s, int level) {
        message = s; messageLevel = level; messageT = 2.2;
    }

    public void setGear(int g) {
        if (g < 0) g = 0;
        if (g > 5) g = 5;
        gear = g;
    }

    /** Tombol starter: hanya bisa kalau mesin mati; wajib kopling ditekan atau gigi N. */
    public boolean starter() {
        if (running) return false;
        if (gear > 0 && !clutchPedal) {
            say("Tekan KOPLING dulu sebelum starter (atau kembalikan ke N)", 2);
            return false;
        }
        running = true;
        rpm = IDLE_RPM;
        say("Mesin menyala", 1);
        return true;
    }

    static double approach(double cur, double target, double maxStep) {
        double d = target - cur;
        if (d > maxStep) d = maxStep;
        if (d < -maxStep) d = -maxStep;
        return cur + d;
    }

    /** kurva torsi: puncak di 3.800 rpm, turun ke atas dan ke bawah */
    public static double torqueCurve(double rpm) {
        double x = (rpm - 3800.0) / 3800.0;
        double c = 1.0 - 0.40 * x * x;
        if (c < 0.45) c = 0.45;
        if (c > 1.0) c = 1.0;
        return c;
    }

    /**
     * @param dt detik (mis. 0.033)
     * @param thr 0..1 gas
     * @param brk true = rem ditekan
     * @param clutch true = pedal kopling ditekan (mesin terlepas / selip)
     * @param slopeDeg kemiringan jalan, positif = menanjak
     */
    public void update(double dt, double thr, boolean brk, boolean clutch, double slopeDeg) {
        if (dt <= 0) return;
        if (dt > 0.1) dt = 0.1;
        throttle = clamp01(thr);
        brake = brk ? 1.0 : 0.0;
        clutchPedal = clutch;
        overRev = false;

        if (messageT > 0) {
            messageT -= dt;
            if (messageT <= 0) { message = ""; messageLevel = 0; }
        }
        if (finished || failed) {
            // dunia berhenti pelan-pelan
            speed = approach(speed, 0, 6.0 * dt);
            if (running) rpm = approach(rpm, IDLE_RPM, 3000.0 * dt);
            return;
        }
        if (running) time += dt;

        double accelDrive = 0.0;
        boolean engaged = gear > 0 && !clutch;

        if (!running) {
            rpm = approach(rpm, 0.0, 4000.0 * dt);
            slip = 0.0;
        } else if (!engaged) {
            // kopling ditekan atau netral: mesin bebas
            double freeTarget = IDLE_RPM + throttle * (MAX_RPM - IDLE_RPM);
            double rate = freeTarget >= rpm ? 5200.0 : 2800.0;
            rpm = approach(rpm, freeTarget, rate * dt);
            slip = 0.0;
        } else {
            double ratio = RATIO[gear];
            double rpmWheel = Math.abs(speed) * ratio * RPM_PER_KMH_PER_RATIO;
            double slipHold = throttle * 3000.0; // rpm yang bisa ditahan kopling selip
            double targetRpm;
            boolean slipping;
            if (speed < -1.5) {
                // mobil meluncur mundur sementara gigi masuk: mesin tertarik mati
                targetRpm = 0.0; slipping = false;
            } else if (rpmWheel >= slipHold && rpmWheel >= IDLE_RPM) {
                // kopling menyambung penuh
                targetRpm = rpmWheel; slipping = false;
            } else if (gear >= 3 && rpmWheel < IDLE_RPM) {
                // start langsung di gigi 3/4/5: tenaga ke roda tidak cukup, mesin tercekik mati
                targetRpm = rpmWheel; slipping = false;
            } else if (slipHold >= STALL_RPM + 150.0) {
                // setengah kopling: mesin ditahan di slipHold
                targetRpm = slipHold; slipping = true;
            } else {
                // gas terlalu kecil: kopling menarik putaran turun sampai mati
                targetRpm = rpmWheel; slipping = false;
            }

            if (targetRpm > MAX_RPM) {
                targetRpm = MAX_RPM;
                overRev = true;
            }
            double rate = targetRpm >= rpm ? 4600.0 : 3400.0;
            rpm = approach(rpm, targetRpm, rate * dt);

            if (overRev) {
                // rev limiter memotong tenaga
                accelDrive = 0.0;
                say("Rpm mentok! Naikkan gigi", 2);
            } else {
                double tq = throttle * torqueCurve(rpm);
                double base = 8.2 * ratio / RATIO[1]; // percepatan km/jam per detik di gigi 1
                accelDrive = tq * base * (slipping ? 0.90 : 1.0);
                slip = slipping ? 1.0 : 0.0;
            }

            if (rpm < STALL_RPM) {
                running = false;
                stalls++;
                rpm = 0.0;
                slip = 0.0;
                say("Mesin mati! Tekan STARTER untuk menyalakan lagi", 2);
            }
        }

        // ---- dinamika kendaraan ----
        double gAcc = -9.81 * Math.sin(Math.toRadians(slopeDeg)) * 3.6; // km/jam per detik
        double drag = -0.00010 * speed * Math.abs(speed);
        double roll = 0.0;
        if (Math.abs(speed) > 0.05) roll = -Math.signum(speed) * 0.9;
        double acc = accelDrive + gAcc + drag + roll;

        if (brk) {
            double step = 16.0 * dt;
            if (Math.abs(speed) <= step) {
                speed = 0.0;
            } else {
                speed -= Math.signum(speed) * step;
            }
        } else {
            double ns = speed + acc * dt;
            // rem mesin: di gigi saat tidak gas, melambat lebih cepat
            if (!running && Math.abs(ns) < 0.25) ns = 0.0;
            speed = ns;
        }
        if (speed < -25.0) speed = -25.0;
        if (speed > 200.0) speed = 200.0;
        if (speed > 0.0) distance += speed / 3.6 * dt;
    }

    private static double clamp01(double v) {
        if (v < 0) return 0.0;
        if (v > 1) return 1.0;
        return v;
    }

    /** skor: makin cepat & makin sedikit mati makin tinggi */
    public static int score(double timeSec, int stalls) {
        int s = 1000 - (int) Math.round(timeSec * 10.0) - stalls * 150;
        return Math.max(0, s);
    }

    /** rpm yang akan dicapai mesin bila kopling ditekan penuh pada gas tertentu */
    public static double freeRpm(double thr) {
        return IDLE_RPM + clamp01(thr) * (MAX_RPM - IDLE_RPM);
    }
}
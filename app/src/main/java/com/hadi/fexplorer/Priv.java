package com.hadi.fexplorer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;

/** Menjalankan perintah shell sebagai root (su). Harus dipanggil dari thread latar. */
public class Priv {

    /** "root" (su) atau "shizuku" */
    public static String mode = "root";

    public static class Result {
        public int code;
        public String out = "";
    }

    public static String q(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }

    public static boolean isRoot() {
        try {
            Result r = run("id");
            return r.code == 0 && r.out.contains("uid=0");
        } catch (Exception e) {
            return false;
        }
    }

    // ---------- Shizuku (lewat refleksi, hanya aktif di Android 7+) ----------

    private static Class<?> shizukuClass() throws ClassNotFoundException {
        return Class.forName("rikka.shizuku.Shizuku");
    }

    /** 0 = Shizuku tidak aktif / tidak ada, 1 = aktif tapi izin belum diberikan, 2 = siap dipakai */
    public static int shizukuState() {
        try {
            Class<?> c = shizukuClass();
            boolean ping = (Boolean) c.getMethod("pingBinder").invoke(null);
            if (!ping) return 0;
            int perm = (Integer) c.getMethod("checkSelfPermission").invoke(null);
            return perm == 0 ? 2 : 1;
        } catch (Throwable t) {
            return 0;
        }
    }

    public static void shizukuRequestPermission(int code) {
        try {
            shizukuClass().getMethod("requestPermission", int.class).invoke(null, code);
        } catch (Throwable ignored) {
        }
    }

    private static Process start(String cmd) throws IOException {
        try {
            if ("shizuku".equals(mode)) {
                Method m = shizukuClass().getDeclaredMethod("newProcess",
                        String[].class, String[].class, String.class);
                m.setAccessible(true);
                return (Process) m.invoke(null, new String[]{"sh", "-c", cmd}, (String[]) null, (String) null);
            }
            return new ProcessBuilder("su", "-c", cmd).start();
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("start gagal: " + e);
        }
    }

    public static Result run(String cmd) throws IOException, InterruptedException {
        Process p = start(cmd);
        final InputStream err = p.getErrorStream();
        Thread drain = new Thread(() -> {
            try {
                byte[] b = new byte[4096];
                while (err.read(b) > 0) { /* buang */ }
            } catch (IOException ignored) {
            }
        });
        drain.start();
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        InputStream in = p.getInputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        Result r = new Result();
        r.code = p.waitFor();
        r.out = bo.toString("UTF-8");
        return r;
    }
}

package com.hadi.fexplorer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Menjalankan perintah shell sebagai root (su). Harus dipanggil dari thread latar. */
public class Priv {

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

    public static Result run(String cmd) throws IOException, InterruptedException {
        Process p = new ProcessBuilder("su", "-c", cmd).redirectErrorStream(false).start();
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

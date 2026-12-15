package com.abangr.apphider;

import java.io.InputStream;

/** Root helpers (Magisk / su). */
final class Shell {
    static boolean su(String cmd) {
        try {
            ProcessBuilder pb = new ProcessBuilder("su", "-c", cmd);
            pb.redirectErrorStream(true);
            Process p = pb.start();
            InputStream in = p.getInputStream();
            byte[] buf = new byte[1024];
            while (in.read(buf) != -1) { /* drain */ }
            return p.waitFor() == 0;
        } catch (Exception e) { return false; }
    }
    static boolean hide(String pkg, boolean forceStop) {
        if (forceStop) su("am force-stop " + pkg);
        return su("pm hide " + pkg) || su("pm disable-user --user 0 " + pkg);
    }
    static boolean unhide(String pkg) {
        boolean a = su("pm unhide " + pkg);
        boolean b = su("pm enable " + pkg);
        return a || b;
    }
}

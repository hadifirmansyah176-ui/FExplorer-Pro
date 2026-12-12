package com.hadi.fexplorer;

import android.os.StatFs;

import java.io.File;
import java.util.Locale;

public class Util {

    public static String size(long b) {
        if (b < 1024) return b + " B";
        if (b < 1024L * 1024) return String.format(Locale.US, "%.1f KB", b / 1024.0);
        if (b < 1024L * 1024 * 1024) return String.format(Locale.US, "%.1f MB", b / 1048576.0);
        return String.format(Locale.US, "%.2f GB", b / 1073741824.0);
    }

    /** Format seperti Symbian: (sisa/total MB) */
    public static String storage(File f) {
        try {
            StatFs s = new StatFs(f.getPath());
            long total = s.getBlockCountLong() * s.getBlockSizeLong();
            long free = s.getAvailableBlocksLong() * s.getBlockSizeLong();
            if (total >= 1024L * 1024 * 1024 * 4) {
                return String.format(Locale.US, "(%.1f/%.1f GB)", free / 1073741824.0, total / 1073741824.0);
            }
            return String.format(Locale.US, "(%d/%d MB)", free / 1048576, total / 1048576);
        } catch (Exception e) {
            return "(?)";
        }
    }
}

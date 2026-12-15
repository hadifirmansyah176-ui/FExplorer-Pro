package com.abangr.apphider;

import android.content.Context;
import android.content.SharedPreferences;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.Set;

/** Keys: locked, hidden, notif (block notifications), fstop (force stop when hidden). */
final class Prefs {
    private final SharedPreferences p;
    Prefs(Context c) { p = c.getApplicationContext().getSharedPreferences("apphider", 0); }

    private Set<String> set(String k) { return new HashSet<>(p.getStringSet(k, new HashSet<String>())); }
    boolean in(String k, String pkg) { return set(k).contains(pkg); }
    void put(String k, String pkg, boolean on) {
        Set<String> s = set(k);
        if (on) s.add(pkg); else s.remove(pkg);
        p.edit().putStringSet(k, s).apply();
    }
    String lockType() { return p.getString("type", "pin"); }
    boolean hasSecret() { return p.contains("secret"); }
    void setSecret(String type, String s) { p.edit().putString("type", type).putString("secret", hash(s)).apply(); }
    boolean check(String s) { return hash(s).equals(p.getString("secret", "")); }
    String alias(String pkg) { return p.getString("alias_" + pkg, ""); }
    void setAlias(String pkg, String a) { p.edit().putString("alias_" + pkg, a).apply(); }

    private static String hash(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(("apphider|" + s).getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) { return s; }
    }
}

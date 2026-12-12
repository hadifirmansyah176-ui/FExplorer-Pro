package com.hadi.fexplorer;

import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Menampilkan "[ processes ]" (proses berjalan) atau "[ tasks ]" (aplikasi terpasang). */
public class InfoListActivity extends BaseActivity {

    private String mode;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        mode = getIntent().getStringExtra("mode");
        bLeft.setText("Options");
        bRight.setText("Back");
        tTitle.setText("proc".equals(mode) ? "Processes" : "Tasks");
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        rows.clear();
        if ("proc".equals(mode)) loadProcesses();
        else loadApps();
        selected = 0;
        refreshList();
    }

    private void loadProcesses() {
        ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        List<ActivityManager.RunningAppProcessInfo> ps = am.getRunningAppProcesses();
        if (ps != null) {
            for (ActivityManager.RunningAppProcessInfo p : ps) {
                rows.add(new Row(R.drawable.ic_app, p.processName, "PID " + p.pid, p));
            }
        }
        tSub.setText("[ processes ]  " + rows.size() + " (Android 5.1+ hanya sebagian)");
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        List<ApplicationInfo> apps = pm.getInstalledApplications(0);
        final ArrayList<Row> tmp = new ArrayList<>();
        for (ApplicationInfo a : apps) {
            boolean system = (a.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                    && (a.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0;
            if (system) continue;
            tmp.add(new Row(R.drawable.ic_app, String.valueOf(pm.getApplicationLabel(a)),
                    Util.size(new File(a.sourceDir).length()), a.packageName));
        }
        Collections.sort(tmp, new Comparator<Row>() {
            @Override
            public int compare(Row x, Row y) {
                return x.title.compareToIgnoreCase(y.title);
            }
        });
        rows.addAll(tmp);
        tSub.setText("[ tasks ]  " + rows.size() + " aplikasi terpasang");
    }

    @Override
    protected void onRowClick(int pos) {
        Object t = rows.get(pos).tag;
        if (t instanceof String) {
            Intent i = getPackageManager().getLaunchIntentForPackage((String) t);
            if (i != null) startActivity(i);
            else toast("Aplikasi ini tidak bisa dibuka");
        } else if (t instanceof ActivityManager.RunningAppProcessInfo) {
            ActivityManager.RunningAppProcessInfo p = (ActivityManager.RunningAppProcessInfo) t;
            new AlertDialog.Builder(this).setTitle(p.processName)
                    .setMessage("PID: " + p.pid + "\nUID: " + p.uid + "\nImportance: " + p.importance)
                    .setPositiveButton("OK", null).show();
        }
    }

    @Override
    protected void onRowLong(int pos) {
        Object t = rows.get(pos).tag;
        if (t instanceof String) {
            final String pkg = (String) t;
            showMenu(rows.get(pos).title, new String[]{"Open", "App info", "Uninstall"}, (d, w) -> {
                if (w == 0) onRowClick(pos);
                else if (w == 1) {
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg)));
                } else {
                    startActivity(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + pkg)));
                }
            });
        } else if (t instanceof ActivityManager.RunningAppProcessInfo) {
            final ActivityManager.RunningAppProcessInfo p = (ActivityManager.RunningAppProcessInfo) t;
            showMenu(p.processName, new String[]{"Kill process"}, (d, w) -> {
                ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
                if (p.pkgList != null) for (String s : p.pkgList) am.killBackgroundProcesses(s);
                toast("Perintah kill dikirim");
                load();
            });
        }
    }

    @Override
    protected void onOptions() {
        showMenu("Options", new String[]{"Refresh", "About"}, (d, w) -> {
            if (w == 0) load();
            else showAbout();
        });
    }
}

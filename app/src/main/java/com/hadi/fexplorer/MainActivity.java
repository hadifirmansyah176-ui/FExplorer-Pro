package com.hadi.fexplorer;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;

import java.io.File;

public class MainActivity extends BaseActivity {

    private boolean askedPermission = false;
    private boolean askedPhone = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        tSub.setText("Tap a drive to open");
        bLeft.setText("Options");
        bRight.setText("Exit");
        ensurePermission();
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
        askPhonePermissionIfNeeded();
    }

    /** Izin baca status telepon hanya diminta jika sistem menolak pembacaan sinyal tanpa izin. */
    private void askPhonePermissionIfNeeded() {
        if (askedPhone || !header.needsPhonePermission || Build.VERSION.SDK_INT < 23) return;
        boolean storageReady = Build.VERSION.SDK_INT >= 30
                || checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        if (!storageReady) return;
        askedPhone = true;
        requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE}, 2);
    }

    private void ensurePermission() {
        if (Build.VERSION.SDK_INT >= 30) {
            if (!Environment.isExternalStorageManager() && !askedPermission) {
                askedPermission = true;
                new AlertDialog.Builder(this)
                        .setTitle("Izin akses file")
                        .setMessage("FExplorer perlu izin \"Akses semua file\" agar bisa menjelajah seluruh penyimpanan.")
                        .setPositiveButton("Buka pengaturan", (d, w) -> {
                            try {
                                startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                        Uri.parse("package:" + getPackageName())));
                            } catch (Exception e) {
                                startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                            }
                        })
                        .setNegativeButton("Nanti", null)
                        .show();
            }
        } else if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE}, 1);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        load();
        header.startPhone();
        askPhonePermissionIfNeeded();
    }

    private void load() {
        rows.clear();
        char letter = 'C';

        File internal = Environment.getExternalStorageDirectory();
        rows.add(new Row(R.drawable.ic_drive, letter + ": " + Util.storage(internal), "<flash>", internal));
        letter++;

        // Kartu SD / penyimpanan eksternal lain
        File[] dirs = getExternalFilesDirs(null);
        if (dirs != null) {
            for (int i = 1; i < dirs.length; i++) {
                if (dirs[i] == null) continue;
                String p = dirs[i].getAbsolutePath();
                int idx = p.indexOf("/Android/data");
                if (idx > 0) {
                    File root = new File(p.substring(0, idx));
                    if (root.exists()) {
                        rows.add(new Row(R.drawable.ic_drive, letter + ": " + Util.storage(root), "<disk>", root));
                        letter++;
                    }
                }
            }
        }

        File sys = new File("/system");
        rows.add(new Row(R.drawable.ic_drive, "Z: " + Util.storage(sys), "<rom>", sys));
        rows.add(new Row(R.drawable.ic_drive, "[ processes ]", "", "proc"));
        rows.add(new Row(R.drawable.ic_drive, "[ tasks ]", "", "apps"));
        rows.add(new Row(R.drawable.ic_drive, "Root: " + Util.storage(new File("/")), "<root>", "rootfs"));

        if (selected >= rows.size()) selected = 0;
        refreshList();
    }

    @Override
    protected void onRowClick(int pos) {
        Object t = rows.get(pos).tag;
        if (t instanceof File) {
            Intent i = new Intent(this, FilesActivity.class);
            i.putExtra("root", ((File) t).getAbsolutePath());
            startActivity(i);
        } else if ("rootfs".equals(t)) {
            openRootDrive();
        } else if (t instanceof String) {
            Intent i = new Intent(this, InfoListActivity.class);
            i.putExtra("mode", (String) t);
            startActivity(i);
        }
    }

    /** Drive Root ("/"): akses penuh jika ada Shizuku/root, jika tidak hanya folder yang boleh dibaca. */
    private void openRootDrive() {
        int st = Priv.shizukuState();
        if (st == 2) {
            startRootBrowser("shizuku");
            return;
        }
        if (st == 1) {
            Priv.shizukuRequestPermission(7002);
            toast("Tekan Izinkan pada dialog Shizuku, lalu ketuk Root lagi");
            return;
        }
        toast("Memeriksa akses root...");
        new Thread(() -> {
            Priv.mode = "root";
            final boolean ok = Priv.isRoot();
            runOnUiThread(() -> {
                if (ok) {
                    startRootBrowser("root");
                } else {
                    toast("Tanpa root/Shizuku, hanya folder yang boleh dibaca sistem yang tampil");
                    Intent i = new Intent(this, FilesActivity.class);
                    i.putExtra("root", "/");
                    startActivity(i);
                }
            });
        }).start();
    }

    private void startRootBrowser(String mode) {
        Intent i = new Intent(this, RootActivity.class);
        i.putExtra("path", "/");
        i.putExtra("mode", mode);
        startActivity(i);
    }

    @Override
    protected void onOptions() {
        showMenu("Options", new String[]{"Refresh", "About", "Exit"}, (d, w) -> {
            if (w == 0) load();
            else if (w == 1) {
                showAbout();
            } else finish();
        });
    }
}

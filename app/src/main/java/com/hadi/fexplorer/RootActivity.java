package com.hadi.fexplorer;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.webkit.MimeTypeMap;
import android.widget.EditText;

import androidx.core.content.FileProvider;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.Locale;

/**
 * Penjelajah folder terkunci (Android/data, Android/obb) pada Android 13+ lewat akses root.
 */
public class RootActivity extends BaseActivity {

    static class Item {
        String name, path;
        boolean dir;
        long size, mod;
    }

    private String root, cur;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        root = getIntent().getStringExtra("path");
        String m = getIntent().getStringExtra("mode");
        Priv.mode = m == null ? "root" : m;
        cur = root;
        bLeft.setText("Options");
        bRight.setText("Back");
        load();
    }

    // ---------- daftar ----------

    private void load() {
        rows.clear();
        tSub.setText("[" + Priv.mode.toUpperCase(Locale.US) + "] " + cur);
        refreshList();
        final String dir = cur;
        new Thread(() -> {
            final ArrayList<Item> items = new ArrayList<>();
            boolean ok = true;
            try {
                String base = dir.equals("/") ? "" : dir;
                String cmd = "stat -c '%F|%s|%Y|%n' " + Priv.q(base + "/") + "* " + Priv.q(base + "/") + ".[!.]* 2>/dev/null";
                Priv.Result r = Priv.run(cmd);
                for (String line : r.out.split("\n")) {
                    String[] p = line.split("\\|", 4);
                    if (p.length < 4) continue;
                    Item it = new Item();
                    it.dir = p[0].startsWith("directory");
                    try {
                        it.size = Long.parseLong(p[1].trim());
                        it.mod = Long.parseLong(p[2].trim()) * 1000L;
                    } catch (NumberFormatException e) {
                        continue;
                    }
                    it.path = p[3];
                    it.name = new File(p[3]).getName();
                    items.add(it);
                }
            } catch (Exception e) {
                ok = false;
            }
            Collections.sort(items, new Comparator<Item>() {
                @Override
                public int compare(Item a, Item d) {
                    if (a.dir != d.dir) return a.dir ? -1 : 1;
                    return a.name.compareToIgnoreCase(d.name);
                }
            });
            final boolean res = ok;
            runOnUiThread(() -> {
                if (!dir.equals(cur)) return; // pengguna sudah pindah folder
                rows.clear();
                if (!cur.equals(root)) rows.add(new Row(R.drawable.ic_up, "..", "", "UP"));
                for (Item it : items) {
                    if (it.dir) rows.add(new Row(R.drawable.ic_folder, it.name, "<dir>", it));
                    else rows.add(new Row(R.drawable.ic_file, it.name, Util.size(it.size), it));
                }
                if (!res) toast("Gagal membaca folder (akses " + Priv.mode + " ditolak?)");
                selected = 0;
                refreshList();
                list.setSelection(0);
            });
        }).start();
    }

    private void goUp() {
        if (!cur.equals(root)) {
            String p = new File(cur).getParent();
            cur = (p == null || p.length() < root.length()) ? root : p;
            load();
        } else finish();
    }

    @Override
    protected void onRightKey() {
        goUp();
    }

    @Override
    protected void onRowClick(int pos) {
        Object t = rows.get(pos).tag;
        if ("UP".equals(t)) {
            goUp();
        } else if (t instanceof Item) {
            Item it = (Item) t;
            if (it.dir) {
                cur = it.path;
                load();
            } else openFile(it);
        }
    }

    @Override
    protected void onRowLong(int pos) {
        Object t = rows.get(pos).tag;
        if (!(t instanceof Item)) return;
        final Item it = (Item) t;
        showMenu(it.name, new String[]{"Open", "Rename", "Delete", "Copy", "Cut", "Copy to storage", "Properties"}, (d, w) -> {
            switch (w) {
                case 0:
                    if (it.dir) {
                        cur = it.path;
                        load();
                    } else openFile(it);
                    break;
                case 1: rename(it); break;
                case 2: confirmDelete(it); break;
                case 3: internalClip = it.path; internalCut = false; toast("Copied: " + it.name); break;
                case 4: internalClip = it.path; internalCut = true; toast("Cut: " + it.name); break;
                case 5: exportItem(it, false); break;
                case 6: properties(it); break;
            }
        });
    }

    // klip internal (file di folder terkunci)
    private static String internalClip;
    private static boolean internalCut;

    @Override
    protected void onOptions() {
        showMenu("Options", new String[]{"New folder", "Paste", "Refresh", "About"}, (d, w) -> {
            switch (w) {
                case 0: newFolder(); break;
                case 1: paste(); break;
                case 2: load(); break;
                case 3: showAbout(); break;
            }
        });
    }

    // ---------- aksi ----------

    /** Menjalankan perintah di thread latar, lalu memuat ulang daftar. */
    private void exec(final String cmd, final String okMsg, final String failMsg) {
        new Thread(() -> {
            boolean ok;
            try {
                ok = Priv.run(cmd).code == 0;
            } catch (Exception e) {
                ok = false;
            }
            final boolean res = ok;
            runOnUiThread(() -> {
                toast(res ? okMsg : failMsg);
                load();
            });
        }).start();
    }

    private void newFolder() {
        final EditText et = new EditText(this);
        et.setHint("Nama folder");
        new AlertDialog.Builder(this).setTitle("New folder").setView(et)
                .setPositiveButton("OK", (d, w) -> {
                    String n = et.getText().toString().trim();
                    if (n.isEmpty()) return;
                    exec("mkdir " + Priv.q(cur + "/" + n), "Folder dibuat", "Gagal membuat folder");
                })
                .setNegativeButton("Batal", null).show();
    }

    private void rename(final Item it) {
        final EditText et = new EditText(this);
        et.setText(it.name);
        new AlertDialog.Builder(this).setTitle("Rename").setView(et)
                .setPositiveButton("OK", (d, w) -> {
                    String n = et.getText().toString().trim();
                    if (n.isEmpty()) return;
                    exec("mv " + Priv.q(it.path) + " " + Priv.q(cur + "/" + n), "Nama diganti", "Gagal mengganti nama");
                })
                .setNegativeButton("Batal", null).show();
    }

    private void confirmDelete(final Item it) {
        new AlertDialog.Builder(this).setTitle("Delete")
                .setMessage("Hapus \"" + it.name + "\"?")
                .setPositiveButton("Hapus", (d, w) -> exec("rm -rf " + Priv.q(it.path), "Dihapus", "Gagal menghapus"))
                .setNegativeButton("Batal", null).show();
    }

    private void paste() {
        String src = internalClip;
        File fileClip = FilesActivity.clip;
        boolean cut;
        if (src != null) {
            cut = internalCut;
        } else if (fileClip != null) {
            src = fileClip.getAbsolutePath();
            cut = FilesActivity.clipCut;
        } else {
            toast("Clipboard kosong");
            return;
        }
        String name = new File(src).getName();
        String cmd = "cp -a " + Priv.q(src) + " " + Priv.q(cur + "/" + name);
        if (cut) cmd += " && rm -rf " + Priv.q(src);
        internalClip = null;
        if (cut) FilesActivity.clip = null;
        exec(cmd, "Selesai", "Gagal menempel");
    }

    private File exportTarget(String name) {
        File base = new File(Environment.getExternalStorageDirectory(), "FExplorer_export");
        File d = new File(base, name);
        int n = 1;
        while (d.exists()) {
            d = new File(base, "copy" + n + "_" + name);
            n++;
        }
        return d;
    }

    private void exportItem(Item it, final boolean thenOpen) {
        final File dest = exportTarget(it.name);
        final String cmd = "mkdir -p " + Priv.q(dest.getParent()) + " && cp -a " + Priv.q(it.path) + " "
                + Priv.q(dest.getAbsolutePath()) + " && chmod -R a+rw " + Priv.q(dest.getAbsolutePath());
        toast("Menyalin...");
        new Thread(() -> {
            boolean ok;
            try {
                ok = Priv.run(cmd).code == 0;
            } catch (Exception e) {
                ok = false;
            }
            final boolean res = ok;
            runOnUiThread(() -> {
                if (!res) {
                    toast("Gagal menyalin");
                } else if (thenOpen) {
                    viewLocal(dest);
                } else {
                    toast("Disalin ke " + dest.getAbsolutePath());
                }
            });
        }).start();
    }

    private void openFile(Item it) {
        exportItem(it, true);
    }

    private void viewLocal(File f) {
        try {
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", f);
            int dot = f.getName().lastIndexOf('.');
            String mime = null;
            if (dot >= 0) {
                mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                        f.getName().substring(dot + 1).toLowerCase(Locale.US));
            }
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, mime == null ? "*/*" : mime);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(i);
        } catch (Exception e) {
            toast("Tidak ada aplikasi untuk membuka file ini");
        }
    }

    private void properties(Item it) {
        StringBuilder sb = new StringBuilder();
        sb.append("Path: ").append(it.path).append("\n");
        sb.append("Type: ").append(it.dir ? "folder" : "file").append("\n");
        if (!it.dir) sb.append("Size: ").append(Util.size(it.size)).append("\n");
        sb.append("Modified: ").append(new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(new Date(it.mod)));
        new AlertDialog.Builder(this).setTitle(it.name).setMessage(sb.toString())
                .setPositiveButton("OK", null).show();
    }
}

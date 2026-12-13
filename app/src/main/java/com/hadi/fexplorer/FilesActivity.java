package com.hadi.fexplorer;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.UriPermission;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.os.Bundle;
import android.webkit.MimeTypeMap;
import android.widget.EditText;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.Locale;

public class FilesActivity extends BaseActivity {

    private File root, cur;
    private int sortMode = 0; // 0 nama, 1 ukuran, 2 tanggal
    private boolean showHidden = true;

    static File clip;
    static boolean clipCut;

    private static final int REQ_SAF = 7001;
    private String pendingKind = "data";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        root = new File(getIntent().getStringExtra("root"));
        cur = root;
        bLeft.setText("Options");
        bRight.setText("Back");
        load();
    }

    private void load() {
        rows.clear();
        tSub.setText(cur.getAbsolutePath());

        if (!cur.equals(root)) {
            rows.add(new Row(R.drawable.ic_up, "..", "", "UP"));
        }
        File[] fs = cur.listFiles();
        if (fs == null) {
            fs = new File[0];
            String p = cur.getAbsolutePath();
            if (android.os.Build.VERSION.SDK_INT >= 30
                    && (p.contains("/Android/data") || p.contains("/Android/obb"))) {
                toast("Folder ini dikunci oleh sistem Android 11+");
            } else {
                toast("Folder tidak bisa dibaca");
            }
        }
        ArrayList<File> all = new ArrayList<>();
        for (File f : fs) {
            if (!showHidden && f.getName().startsWith(".")) continue;
            all.add(f);
        }
        final int mode = sortMode;
        java.util.Collections.sort(all, new Comparator<File>() {
            @Override
            public int compare(File a, File c) {
                if (a.isDirectory() != c.isDirectory()) return a.isDirectory() ? -1 : 1;
                if (mode == 1 && !a.isDirectory()) return Long.compare(c.length(), a.length());
                if (mode == 2) return Long.compare(c.lastModified(), a.lastModified());
                return a.getName().compareToIgnoreCase(c.getName());
            }
        });
        for (File f : all) {
            if (f.isDirectory()) rows.add(new Row(R.drawable.ic_folder, f.getName(), "<dir>", f));
            else rows.add(new Row(R.drawable.ic_file, f.getName(), Util.size(f.length()), f));
        }
        selected = 0;
        refreshList();
        list.setSelection(0);
    }

    @Override
    protected void onRightKey() {
        if (!cur.equals(root) && cur.getParentFile() != null) {
            cur = cur.getParentFile();
            load();
        } else finish();
    }

    @Override
    protected void onRowClick(int pos) {
        Object t = rows.get(pos).tag;
        if ("UP".equals(t)) {
            cur = cur.getParentFile();
            load();
        } else if (t instanceof File) {
            File f = (File) t;
            if (f.isDirectory()) enterDir(f);
            else openFile(f);
        }
    }

    @Override
    protected void onRowLong(int pos) {
        Object t = rows.get(pos).tag;
        if (!(t instanceof File)) return;
        final File f = (File) t;
        showMenu(f.getName(), new String[]{"Open", "Rename", "Delete", "Copy", "Cut", "Properties"}, (d, w) -> {
            switch (w) {
                case 0:
                    if (f.isDirectory()) enterDir(f);
                    else openFile(f);
                    break;
                case 1: rename(f); break;
                case 2: confirmDelete(f); break;
                case 3: clip = f; clipCut = false; toast("Copied: " + f.getName()); break;
                case 4: clip = f; clipCut = true; toast("Cut: " + f.getName()); break;
                case 5: properties(f); break;
            }
        });
    }

    @Override
    protected void onOptions() {
        String[] items = {"New folder", "Paste", "Sort by...", showHidden ? "Hide hidden files" : "Show hidden files", "Refresh", "About"};
        showMenu("Options", items, (d, w) -> {
            switch (w) {
                case 0: newFolder(); break;
                case 1: paste(); break;
                case 2:
                    showMenu("Sort by", new String[]{"Name", "Size", "Date"}, (d2, w2) -> {
                        sortMode = w2;
                        load();
                    });
                    break;
                case 3: showHidden = !showHidden; load(); break;
                case 4: load(); break;
                case 5: showAbout(); break;
            }
        });
    }

    // ---------- folder yang dikunci Android 11+ ----------

    private void enterDir(File f) {
        if (isLockedDir(f)) {
            openSaf(f);
            return;
        }
        cur = f;
        load();
    }

    /** Android/data dan Android/obb di penyimpanan utama pada Android 11+. */
    private boolean isLockedDir(File f) {
        if (Build.VERSION.SDK_INT < 30) return false;
        File p = f.getParentFile();
        if (p == null || !p.getName().equals("Android")) return false;
        File gp = p.getParentFile();
        String n = f.getName();
        return gp != null && gp.equals(Environment.getExternalStorageDirectory())
                && (n.equals("data") || n.equals("obb"));
    }

    private boolean hasTreePermission(Uri u) {
        for (UriPermission up : getContentResolver().getPersistedUriPermissions()) {
            if (up.getUri().equals(u) && up.isReadPermission() && up.isWritePermission()) return true;
        }
        return false;
    }

    private void startSaf(Uri u, String kind) {
        Intent i = new Intent(this, SafActivity.class);
        i.putExtra("tree", u.toString());
        i.putExtra("title", "Android/" + kind);
        startActivity(i);
    }

    /** Android 13+: pemilih folder ditolak sistem; gunakan Shizuku atau root. */
    private void openRoot(final File f) {
        int st = Priv.shizukuState();
        if (st == 2) {
            startPriv(f, "shizuku");
            return;
        }
        if (st == 1) {
            Priv.shizukuRequestPermission(7002);
            toast("Tekan Izinkan pada dialog Shizuku, lalu ketuk folder ini lagi");
            return;
        }
        toast("Memeriksa akses root...");
        new Thread(() -> {
            Priv.mode = "root";
            final boolean ok = Priv.isRoot();
            runOnUiThread(() -> {
                if (ok) startPriv(f, "root");
                else showShizukuHelp(f);
            });
        }).start();
    }

    private void startPriv(File f, String mode) {
        Intent i = new Intent(this, RootActivity.class);
        i.putExtra("path", f.getAbsolutePath());
        i.putExtra("mode", mode);
        startActivity(i);
    }

    private void showShizukuHelp(File f) {
        final Intent launch = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
        String msg = "Android 13 ke atas mengunci Android/" + f.getName() + " untuk semua aplikasi biasa.\n\n"
                + "Tanpa root, gunakan Shizuku:\n"
                + "1. Pasang dan buka aplikasi Shizuku.\n"
                + "2. Pilih \"Start via Wireless debugging\" dan ikuti langkahnya (butuh Wi-Fi).\n"
                + "3. Kembali ke sini, ketuk folder ini lagi, lalu tekan Izinkan.\n\n"
                + "Shizuku perlu dihidupkan lagi setiap HP dinyalakan ulang.";
        new AlertDialog.Builder(this).setTitle("Folder terkunci Android")
                .setMessage(msg)
                .setPositiveButton(launch != null ? "Buka Shizuku" : "Unduh Shizuku", (d, w) -> {
                    try {
                        if (launch != null) startActivity(launch);
                        else startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")));
                    } catch (Exception e) {
                        toast("Tidak bisa membuka Shizuku");
                    }
                })
                .setNegativeButton("Tutup", null).show();
    }

    private void openSaf(File f) {
        if (Build.VERSION.SDK_INT >= 33) {
            openRoot(f);
            return;
        }
        final String kind = f.getName();
        SharedPreferences sp = getSharedPreferences("saf", MODE_PRIVATE);
        String saved = sp.getString("tree_" + kind, null);
        if (saved != null) {
            Uri u = Uri.parse(saved);
            if (hasTreePermission(u)) {
                startSaf(u, kind);
                return;
            }
        }
        pendingKind = kind;
        String msg = Build.VERSION.SDK_INT >= 33
                ? "Android 13 ke atas memblokir akses ke folder ini untuk semua aplikasi, jadi pemilih folder kemungkinan menolak. Anda tetap bisa mencoba."
                : "Android 11+ mengunci folder Android/" + kind + ". Tekan \"Beri akses\", lalu di layar berikutnya tekan \"Gunakan folder ini\" dan \"Izinkan\". Setelah itu isi folder bisa dibuka, diedit, dan dihapus.";
        new AlertDialog.Builder(this).setTitle("Beri akses folder")
                .setMessage(msg)
                .setPositiveButton("Beri akses", (d, w) -> {
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
                    i.putExtra(DocumentsContract.EXTRA_INITIAL_URI,
                            DocumentsContract.buildDocumentUri("com.android.externalstorage.documents",
                                    "primary:Android/" + kind));
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                            | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                            | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                            | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
                    try {
                        startActivityForResult(i, REQ_SAF);
                    } catch (Exception e) {
                        toast("Pemilih folder tidak tersedia");
                    }
                })
                .setNegativeButton("Batal", null).show();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_SAF) return;
        if (res != RESULT_OK || data == null || data.getData() == null) {
            toast("Akses tidak diberikan. Di Android 13+ sistem memang menolak folder ini.");
            return;
        }
        Uri u = data.getData();
        String id;
        try {
            id = DocumentsContract.getTreeDocumentId(u);
        } catch (Exception e) {
            id = "";
        }
        if (!("primary:Android/" + pendingKind).equals(id)) {
            toast("Pilih folder Android/" + pendingKind + " yang benar");
            return;
        }
        try {
            getContentResolver().takePersistableUriPermission(u,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        } catch (Exception e) {
            toast("Gagal menyimpan izin akses");
            return;
        }
        getSharedPreferences("saf", MODE_PRIVATE).edit().putString("tree_" + pendingKind, u.toString()).apply();
        startSaf(u, pendingKind);
    }

    // ---------- aksi file ----------

    private void openFile(File f) {
        try {
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", f);
            String ext = MimeTypeMap.getFileExtensionFromUrl(Uri.fromFile(f).toString());
            String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext == null ? "" : ext.toLowerCase(Locale.US));
            if (mime == null) mime = "*/*";
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, mime);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(i);
        } catch (Exception e) {
            toast("Tidak ada aplikasi untuk membuka file ini");
        }
    }

    private void newFolder() {
        final EditText et = new EditText(this);
        et.setHint("Nama folder");
        new AlertDialog.Builder(this).setTitle("New folder").setView(et)
                .setPositiveButton("OK", (d, w) -> {
                    String n = et.getText().toString().trim();
                    if (n.isEmpty()) return;
                    if (new File(cur, n).mkdirs()) load();
                    else toast("Gagal membuat folder");
                })
                .setNegativeButton("Batal", null).show();
    }

    private void rename(final File f) {
        final EditText et = new EditText(this);
        et.setText(f.getName());
        new AlertDialog.Builder(this).setTitle("Rename").setView(et)
                .setPositiveButton("OK", (d, w) -> {
                    String n = et.getText().toString().trim();
                    if (n.isEmpty()) return;
                    if (f.renameTo(new File(f.getParentFile(), n))) load();
                    else toast("Gagal mengganti nama");
                })
                .setNegativeButton("Batal", null).show();
    }

    private void confirmDelete(final File f) {
        new AlertDialog.Builder(this).setTitle("Delete")
                .setMessage("Hapus \"" + f.getName() + "\"?")
                .setPositiveButton("Hapus", (d, w) -> new Thread(() -> {
                    boolean ok = deleteRec(f);
                    runOnUiThread(() -> {
                        toast(ok ? "Dihapus" : "Gagal menghapus");
                        load();
                    });
                }).start())
                .setNegativeButton("Batal", null).show();
    }

    private void paste() {
        if (clip == null) {
            toast("Clipboard kosong");
            return;
        }
        final File src = clip;
        final boolean cut = clipCut;
        if (cur.getAbsolutePath().startsWith(src.getAbsolutePath() + "/")) {
            toast("Tidak bisa menempel ke dalam dirinya sendiri");
            return;
        }
        File d = new File(cur, src.getName());
        int n = 1;
        while (d.exists()) {
            d = new File(cur, "copy" + n + "_" + src.getName());
            n++;
        }
        final File dest = d;
        toast("Memproses...");
        new Thread(() -> {
            boolean ok;
            try {
                if (cut && src.renameTo(dest)) {
                    ok = true;
                } else {
                    copyRec(src, dest);
                    if (cut) deleteRec(src);
                    ok = true;
                }
            } catch (IOException e) {
                ok = false;
            }
            final boolean res = ok;
            runOnUiThread(() -> {
                if (res && cut) clip = null;
                toast(res ? "Selesai" : "Gagal");
                load();
            });
        }).start();
    }

    private void properties(File f) {
        StringBuilder sb = new StringBuilder();
        sb.append("Path: ").append(f.getAbsolutePath()).append("\n");
        if (f.isDirectory()) {
            String[] c = f.list();
            sb.append("Type: folder\nItems: ").append(c == null ? 0 : c.length).append("\n");
        } else {
            sb.append("Size: ").append(Util.size(f.length())).append("\n");
        }
        sb.append("Modified: ").append(new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(new Date(f.lastModified()))).append("\n");
        sb.append("Read: ").append(f.canRead() ? "yes" : "no").append("  Write: ").append(f.canWrite() ? "yes" : "no");
        new AlertDialog.Builder(this).setTitle(f.getName()).setMessage(sb.toString())
                .setPositiveButton("OK", null).show();
    }

    private static boolean deleteRec(File f) {
        if (f.isDirectory()) {
            File[] c = f.listFiles();
            if (c != null) for (File x : c) deleteRec(x);
        }
        return f.delete();
    }

    private static void copyRec(File s, File d) throws IOException {
        if (s.isDirectory()) {
            if (!d.mkdirs() && !d.isDirectory()) throw new IOException("mkdir");
            File[] c = s.listFiles();
            if (c != null) for (File x : c) copyRec(x, new File(d, x.getName()));
        } else {
            try (InputStream in = new FileInputStream(s); OutputStream out = new FileOutputStream(d)) {
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
        }
    }
}

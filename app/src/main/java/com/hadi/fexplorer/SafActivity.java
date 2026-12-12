package com.hadi.fexplorer;

import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.webkit.MimeTypeMap;
import android.widget.EditText;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.Locale;

/**
 * Menjelajah Android/data atau Android/obb pada Android 11+ lewat Storage Access Framework
 * (akses yang diberikan sendiri oleh pengguna melalui pemilih folder sistem).
 */
public class SafActivity extends BaseActivity {

    static class Item {
        String id, name, mime;
        long size, mod;
        boolean dir;
    }

    private Uri tree;
    private String rootDoc, curDoc;
    private final ArrayList<String> stack = new ArrayList<>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        tree = Uri.parse(getIntent().getStringExtra("tree"));
        rootDoc = DocumentsContract.getTreeDocumentId(tree);
        curDoc = rootDoc;
        bLeft.setText("Options");
        bRight.setText("Back");
        load();
    }

    // ---------- helper SAF ----------

    private Uri docUri(String id) {
        return DocumentsContract.buildDocumentUriUsingTree(tree, id);
    }

    private ArrayList<Item> list(String docId) {
        ArrayList<Item> out = new ArrayList<>();
        Uri ch = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId);
        Cursor c = null;
        try {
            c = getContentResolver().query(ch, new String[]{
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED}, null, null, null);
            while (c != null && c.moveToNext()) {
                Item it = new Item();
                it.id = c.getString(0);
                it.name = c.getString(1);
                it.mime = c.getString(2);
                it.size = c.isNull(3) ? 0 : c.getLong(3);
                it.mod = c.isNull(4) ? 0 : c.getLong(4);
                it.dir = DocumentsContract.Document.MIME_TYPE_DIR.equals(it.mime);
                out.add(it);
            }
        } catch (Exception e) {
            // dibiarkan: daftar kosong
        } finally {
            if (c != null) c.close();
        }
        Collections.sort(out, new Comparator<Item>() {
            @Override
            public int compare(Item a, Item d) {
                if (a.dir != d.dir) return a.dir ? -1 : 1;
                return a.name.compareToIgnoreCase(d.name);
            }
        });
        return out;
    }

    private static void copyStream(InputStream in, OutputStream out) throws IOException {
        byte[] buf = new byte[64 * 1024];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
    }

    private static String mimeOf(String name) {
        int i = name.lastIndexOf('.');
        if (i >= 0) {
            String m = MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                    name.substring(i + 1).toLowerCase(Locale.US));
            if (m != null) return m;
        }
        return "application/octet-stream";
    }

    // ---------- daftar ----------

    private void load() {
        rows.clear();
        tSub.setText("[SAF] " + curDoc.substring(curDoc.indexOf(':') + 1));
        if (!curDoc.equals(rootDoc)) rows.add(new Row(R.drawable.ic_up, "..", "", "UP"));
        for (Item it : list(curDoc)) {
            if (it.dir) rows.add(new Row(R.drawable.ic_folder, it.name, "<dir>", it));
            else rows.add(new Row(R.drawable.ic_file, it.name, Util.size(it.size), it));
        }
        selected = 0;
        refreshList();
        list.setSelection(0);
    }

    private void goUp() {
        if (!stack.isEmpty()) {
            curDoc = stack.remove(stack.size() - 1);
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
                stack.add(curDoc);
                curDoc = it.id;
                load();
            } else open(it);
        }
    }

    @Override
    protected void onRowLong(int pos) {
        Object t = rows.get(pos).tag;
        if (!(t instanceof Item)) return;
        final Item it = (Item) t;
        showMenu(it.name, new String[]{"Open", "Rename", "Delete", "Copy to storage", "Properties"}, (d, w) -> {
            switch (w) {
                case 0:
                    if (it.dir) {
                        stack.add(curDoc);
                        curDoc = it.id;
                        load();
                    } else open(it);
                    break;
                case 1: rename(it); break;
                case 2: confirmDelete(it); break;
                case 3: exportItem(it); break;
                case 4: properties(it); break;
            }
        });
    }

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

    private void open(Item it) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW);
            String m = (it.mime == null || it.mime.isEmpty()) ? mimeOf(it.name) : it.mime;
            i.setDataAndType(docUri(it.id), m);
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
                    try {
                        Uri r = DocumentsContract.createDocument(getContentResolver(), docUri(curDoc),
                                DocumentsContract.Document.MIME_TYPE_DIR, n);
                        if (r == null) toast("Gagal membuat folder");
                    } catch (Exception e) {
                        toast("Gagal membuat folder");
                    }
                    load();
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
                    try {
                        Uri r = DocumentsContract.renameDocument(getContentResolver(), docUri(it.id), n);
                        if (r == null) toast("Gagal mengganti nama");
                    } catch (Exception e) {
                        toast("Gagal mengganti nama");
                    }
                    load();
                })
                .setNegativeButton("Batal", null).show();
    }

    private void confirmDelete(final Item it) {
        new AlertDialog.Builder(this).setTitle("Delete")
                .setMessage("Hapus \"" + it.name + "\"?")
                .setPositiveButton("Hapus", (d, w) -> new Thread(() -> {
                    boolean ok;
                    try {
                        ok = DocumentsContract.deleteDocument(getContentResolver(), docUri(it.id));
                    } catch (Exception e) {
                        ok = false;
                    }
                    final boolean res = ok;
                    runOnUiThread(() -> {
                        toast(res ? "Dihapus" : "Gagal menghapus");
                        load();
                    });
                }).start())
                .setNegativeButton("Batal", null).show();
    }

    private void properties(Item it) {
        StringBuilder sb = new StringBuilder();
        sb.append("Path: ").append(it.id.substring(it.id.indexOf(':') + 1)).append("\n");
        if (it.dir) sb.append("Type: folder\nItems: ").append(list(it.id).size()).append("\n");
        else sb.append("Type: ").append(it.mime).append("\nSize: ").append(Util.size(it.size)).append("\n");
        if (it.mod > 0) {
            sb.append("Modified: ").append(new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US)
                    .format(new Date(it.mod)));
        }
        new AlertDialog.Builder(this).setTitle(it.name).setMessage(sb.toString())
                .setPositiveButton("OK", null).show();
    }

    // ---------- salin keluar / masuk ----------

    private void exportItem(final Item it) {
        File base = new File(Environment.getExternalStorageDirectory(), "FExplorer_export");
        File d = new File(base, it.name);
        int n = 1;
        while (d.exists()) {
            d = new File(base, "copy" + n + "_" + it.name);
            n++;
        }
        final File dest = d;
        toast("Menyalin...");
        new Thread(() -> {
            boolean ok;
            try {
                base.mkdirs();
                exportRec(it, dest);
                ok = true;
            } catch (Exception e) {
                ok = false;
            }
            final boolean res = ok;
            runOnUiThread(() -> toast(res ? "Disalin ke " + dest.getAbsolutePath() : "Gagal menyalin"));
        }).start();
    }

    private void exportRec(Item it, File dest) throws IOException {
        if (it.dir) {
            if (!dest.mkdirs() && !dest.isDirectory()) throw new IOException("mkdir");
            for (Item c : list(it.id)) exportRec(c, new File(dest, c.name));
        } else {
            try (InputStream in = getContentResolver().openInputStream(docUri(it.id));
                 OutputStream out = new FileOutputStream(dest)) {
                if (in == null) throw new IOException("open");
                copyStream(in, out);
            }
        }
    }

    private void paste() {
        final File src = FilesActivity.clip;
        if (src == null) {
            toast("Clipboard kosong (salin file dulu dari layar drive)");
            return;
        }
        final boolean cut = FilesActivity.clipCut;
        final String target = curDoc;
        toast("Memproses...");
        new Thread(() -> {
            boolean ok;
            try {
                importRec(src, target);
                if (cut) deleteRec(src);
                ok = true;
            } catch (Exception e) {
                ok = false;
            }
            final boolean res = ok;
            runOnUiThread(() -> {
                if (res && cut) FilesActivity.clip = null;
                toast(res ? "Selesai" : "Gagal");
                load();
            });
        }).start();
    }

    private void importRec(File src, String parentDoc) throws IOException {
        if (src.isDirectory()) {
            Uri nu = DocumentsContract.createDocument(getContentResolver(), docUri(parentDoc),
                    DocumentsContract.Document.MIME_TYPE_DIR, src.getName());
            if (nu == null) throw new IOException("mkdir");
            String nid = DocumentsContract.getDocumentId(nu);
            File[] cs = src.listFiles();
            if (cs != null) for (File c : cs) importRec(c, nid);
        } else {
            Uri nu = DocumentsContract.createDocument(getContentResolver(), docUri(parentDoc),
                    mimeOf(src.getName()), src.getName());
            if (nu == null) throw new IOException("create");
            try (InputStream in = new FileInputStream(src);
                 OutputStream out = getContentResolver().openOutputStream(nu)) {
                if (out == null) throw new IOException("open");
                copyStream(in, out);
            }
        }
    }

    private static boolean deleteRec(File f) {
        if (f.isDirectory()) {
            File[] c = f.listFiles();
            if (c != null) for (File x : c) deleteRec(x);
        }
        return f.delete();
    }
}

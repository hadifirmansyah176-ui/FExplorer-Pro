package com.hadi.fexplorer;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;

/** Layar dasar bergaya Symbian: header, daftar, dan softkey Options / Back di bawah. */
public abstract class BaseActivity extends Activity {

    protected ListView list;
    protected TextView tTitle, tSub, bLeft, bRight;
    protected HeaderView header;
    protected final ArrayList<Row> rows = new ArrayList<>();
    protected RowAdapter adapter;
    protected int selected = 0;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.screen);
        list = (ListView) findViewById(R.id.list);
        header = (HeaderView) findViewById(R.id.header);
        tTitle = (TextView) findViewById(R.id.tTitle);
        tSub = (TextView) findViewById(R.id.tSub);
        bLeft = (TextView) findViewById(R.id.bLeft);
        bRight = (TextView) findViewById(R.id.bRight);
        adapter = new RowAdapter();
        list.setAdapter(adapter);

        list.setOnItemClickListener((p, v, pos, id) -> {
            selected = pos;
            adapter.notifyDataSetChanged();
            onRowClick(pos);
        });
        list.setOnItemLongClickListener((p, v, pos, id) -> {
            selected = pos;
            adapter.notifyDataSetChanged();
            onRowLong(pos);
            return true;
        });
        bLeft.setOnClickListener(v -> onOptions());
        bRight.setOnClickListener(v -> onRightKey());
    }

    protected void onRowClick(int pos) {}

    protected void onRowLong(int pos) {}

    protected void onOptions() {}

    protected void onRightKey() {
        finish();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            onOptions();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public void onBackPressed() {
        onRightKey();
    }

    protected void showMenu(String title, String[] items, DialogInterface.OnClickListener l) {
        new AlertDialog.Builder(this).setTitle(title).setItems(items, l).show();
    }

    protected void showAbout() {
        new AlertDialog.Builder(this)
                .setTitle("FExplorer Pro")
                .setMessage("File manager untuk Android 5.0+\nTerinspirasi dari FExplorer Symbian.\n\n"
                        + "Aplikasi ini hanya untuk hiburan Pribadi tidak dijual belikan.\n"
                        + "Versi saat ini : V.1.0.\n"
                        + "By.Anonim 12/2026.\n"
                        + "Abang R.")
                .setPositiveButton("OK", null).show();
    }

    protected void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    protected void refreshList() {
        adapter.notifyDataSetChanged();
    }

    class RowAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return rows.size();
        }

        @Override
        public Object getItem(int i) {
            return rows.get(i);
        }

        @Override
        public long getItemId(int i) {
            return i;
        }

        @Override
        public View getView(int i, View v, ViewGroup parent) {
            if (v == null) {
                v = LayoutInflater.from(BaseActivity.this).inflate(R.layout.item_row, parent, false);
            }
            Row r = rows.get(i);
            ((ImageView) v.findViewById(R.id.rIcon)).setImageResource(r.icon);
            ((TextView) v.findViewById(R.id.rTitle)).setText(r.title);
            ((TextView) v.findViewById(R.id.rRight)).setText(r.right);
            v.setBackgroundResource(i == selected ? R.drawable.row_sel : 0);
            return v;
        }
    }
}

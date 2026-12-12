package com.hadi.fexplorer;

public class Row {
    public int icon;
    public String title;
    public String right;
    public Object tag;

    public Row(int icon, String title, String right, Object tag) {
        this.icon = icon;
        this.title = title;
        this.right = right == null ? "" : right;
        this.tag = tag;
    }
}

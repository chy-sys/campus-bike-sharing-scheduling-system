package com.example.bikeuserapp.util;

/** 下拉/列表选项：显示文案 + 后端主键 */
public class Option {

    public final long id;
    public final String label;
    public final long extraId;

    public Option(long id, String label) {
        this(id, label, 0);
    }

    public Option(long id, String label, long extraId) {
        this.id = id;
        this.label = label;
        this.extraId = extraId;
    }

    @Override
    public String toString() {
        return label;
    }
}

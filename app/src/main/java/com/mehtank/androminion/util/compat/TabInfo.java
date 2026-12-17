package com.mehtank.androminion.util.compat;

public class TabInfo {
    private final Class<?> fragment;
    private final int textId;

    public TabInfo(Class<?> fragment, int textId) {
        this.fragment = fragment;
        this.textId = textId;
    }

    public Class<?> getFragmentClass() {
        return fragment;
    }

    public int getTextId() {
        return textId;
    }
}

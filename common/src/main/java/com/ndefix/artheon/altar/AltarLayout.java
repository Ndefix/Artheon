package com.ndefix.artheon.altar;

/** Pixel layout of the altar GUI, relative to its top-left corner. Shared by the menu (slots) and the screen. */
public final class AltarLayout {

    public static final int WIDTH = 220;
    public static final int HEIGHT = 236;

    public static final int TITLE_Y = 6;
    public static final int BALANCE_Y = 21;
    public static final int BUTTON_X = 112;
    public static final int BUTTON_Y = 16;
    public static final int BUTTON_W = 98;
    public static final int BUTTON_H = 16;
    public static final int HEADER_LINE_Y = 35;

    /** Item origin of the artifact slot (centered, the root of the tree). */
    public static final int ARTIFACT_X = 102;
    public static final int ARTIFACT_Y = 40;
    public static final int JUNCTION_Y = 63;

    /** Scrollable area of the tree. */
    public static final int VIEW_TOP = 66;
    public static final int VIEW_BOTTOM = 148;

    public static final int INV_X = 29;
    public static final int INV_Y = 154;
    public static final int HOTBAR_Y = 212;

    private AltarLayout() {
    }
}
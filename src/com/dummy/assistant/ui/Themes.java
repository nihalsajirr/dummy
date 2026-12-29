package com.dummy.assistant.ui;

/** The cinematic background themes. Plain numbers, so they can be checked on a computer. */
public final class Themes {
    public static final String[] NAMES =
            {"Obsidian", "Midnight", "Burgundy", "Emerald", "Titanium", "Aurora", "Ember"};

    /** Gradient from the top left to the bottom right. */
    static final int[][] BASE = {
            {0xff2c3036, 0xff16181c, 0xff08090b},
            {0xff263a55, 0xff111f36, 0xff060a15},
            {0xff4c1322, 0xff2a0a15, 0xff0e0408},
            {0xff14402f, 0xff0a261d, 0xff040e0b},
            {0xff48505a, 0xff2d343f, 0xff131820},
            {0xff16454c, 0xff1c2443, 0xff2a1a45},
            {0xff50321a, 0xff2d1b0c, 0xff0e0805},
    };

    /** Two soft lights laid over the gradient. */
    static final int[][] LIGHT = {
            {0xff59616c, 0xff3a3e46},
            {0xff6385a8, 0xff2f4a70},
            {0xff8a2a40, 0xff5c1730},
            {0xff578f76, 0xff1f6148},
            {0xff6b7480, 0xff3f495a},
            {0xff46908b, 0xff6b4c9c},
            {0xff94602a, 0xff6e3d18},
    };

    private Themes() {}

    public static int count() { return NAMES.length; }

    /** The three gradient colours, for a small preview swatch. */
    public static int[] colours(int index) { return BASE[index].clone(); }

    /** Version 0.3 had five scenes (Aurora, Emerald, Amber, Violet, Ocean); find the closest theme. */
    public static int fromOldScene(int old) {
        int[] map = {5, 3, 6, 5, 1};
        return old >= 0 && old < map.length ? map[old] : 0;
    }
}

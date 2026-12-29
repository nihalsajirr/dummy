package com.dummy.assistant.ui;

import java.util.Locale;

/** Reading and writing #RRGGBB colours. No Android types, so it can be tested on a computer. */
public final class HexColour {
    /** The default chat background. */
    public static final int GREY = 0xff4a4d52;
    private static final double BRIGHTEST = 0.45;

    private HexColour() {}

    /** Accepts RRGGBB or RGB, with or without '#'. Returns null if it is not a colour. */
    public static Integer parse(String text) {
        String s = text.trim();
        if (s.startsWith("#")) s = s.substring(1);
        if (!s.matches("[0-9a-fA-F]{3}|[0-9a-fA-F]{6}")) return null;
        if (s.length() == 3) {
            s = "" + s.charAt(0) + s.charAt(0) + s.charAt(1) + s.charAt(1) + s.charAt(2) + s.charAt(2);
        }
        return 0xff000000 | Integer.parseInt(s, 16);
    }

    public static String format(int colour) {
        return String.format(Locale.ROOT, "#%06X", colour & 0xffffff);
    }

    private static double brightness(int c) {
        return (0.299 * ((c >> 16) & 255) + 0.587 * ((c >> 8) & 255) + 0.114 * (c & 255)) / 255;
    }

    /** The colour actually shown: light colours are darkened so that white text stays readable. */
    public static int readable(int colour) {
        double b = brightness(colour);
        if (b <= BRIGHTEST) return colour;
        double k = BRIGHTEST / b;
        int r = (int) (((colour >> 16) & 255) * k);
        int g = (int) (((colour >> 8) & 255) * k);
        int bl = (int) ((colour & 255) * k);
        return 0xff000000 | r << 16 | g << 8 | bl;
    }
}

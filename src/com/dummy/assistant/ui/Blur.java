package com.dummy.assistant.ui;

/** Box blur; three passes look close to a Gaussian. Used only on the small backdrop copy. */
final class Blur {
    private Blur() {}

    static void box(int[] pixels, int w, int h, int radius, int passes) {
        int[] tmp = new int[pixels.length];
        for (int i = 0; i < passes; i++) {
            pass(pixels, tmp, w, h, radius, 1, w);  // rows
            pass(tmp, pixels, h, w, radius, w, 1);  // columns
        }
    }

    /** Gives the frosted copy a little more colour and light, once, so drawing costs nothing extra. */
    static void lift(int[] pixels, float saturation, int light) {
        for (int i = 0; i < pixels.length; i++) {
            int c = pixels[i], r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
            float grey = 0.299f * r + 0.587f * g + 0.114f * b;
            r = byteValue(grey + (r - grey) * saturation + light);
            g = byteValue(grey + (g - grey) * saturation + light);
            b = byteValue(grey + (b - grey) * saturation + light);
            pixels[i] = 0xff000000 | r << 16 | g << 8 | b;
        }
    }

    private static int byteValue(float v) {
        return v < 0 ? 0 : v > 255 ? 255 : (int) v;
    }

    private static void pass(int[] in, int[] out, int length, int lines, int radius, int step, int lineStep) {
        int size = radius * 2 + 1;
        for (int line = 0; line < lines; line++) {
            int start = line * lineStep;
            int r = 0, g = 0, b = 0;
            for (int i = -radius; i <= radius; i++) {
                int c = in[start + clamp(i, length) * step];
                r += (c >> 16) & 255; g += (c >> 8) & 255; b += c & 255;
            }
            for (int i = 0; i < length; i++) {
                out[start + i * step] = 0xff000000 | (r / size << 16) | (g / size << 8) | (b / size);
                int add = in[start + clamp(i + radius + 1, length) * step];
                int drop = in[start + clamp(i - radius, length) * step];
                r += ((add >> 16) & 255) - ((drop >> 16) & 255);
                g += ((add >> 8) & 255) - ((drop >> 8) & 255);
                b += (add & 255) - (drop & 255);
            }
        }
    }

    private static int clamp(int i, int length) {
        return i < 0 ? 0 : i >= length ? length - 1 : i;
    }
}

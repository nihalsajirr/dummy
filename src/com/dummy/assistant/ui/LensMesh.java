package com.dummy.assistant.ui;

/**
 * Geometry of the bending rim of a rounded rectangle: concentric contours joined by
 * triangles. Each vertex also records where it should sample the background, pushed
 * outwards most at the very edge, like a lens. Built once per size, then reused.
 */
final class LensMesh {
    private static final float[] RINGS = {0f, 0.1f, 0.22f, 0.37f, 0.55f, 0.76f, 1f};
    private static final int CORNER_STEPS = 9;

    final float[] verts, samples;
    final short[] indices;

    LensMesh(float w, float h, float radius, float depth) {
        int around = 4 * (CORNER_STEPS + 1);
        verts = new float[RINGS.length * around * 2];
        samples = new float[verts.length];
        indices = new short[(RINGS.length - 1) * around * 6];
        int at = 0;
        for (float ring : RINGS) {
            float inset = ring * depth;
            float r = Math.max(0.5f, radius - inset);
            float fade = 1f - ring;
            float bend = depth * 1.5f * fade * fade * (float) Math.sqrt(fade);
            for (int corner = 0; corner < 4; corner++) {
                // corner order: top left, top right, bottom right, bottom left
                float cx = corner == 0 || corner == 3 ? inset + r : w - inset - r;
                float cy = corner < 2 ? inset + r : h - inset - r;
                for (int step = 0; step <= CORNER_STEPS; step++) {
                    double angle = Math.PI * (1 + corner * 0.5 + step * 0.5 / CORNER_STEPS);
                    float nx = (float) Math.cos(angle), ny = (float) Math.sin(angle);
                    verts[at] = cx + nx * r;
                    verts[at + 1] = cy + ny * r;
                    samples[at] = verts[at] + nx * bend;
                    samples[at + 1] = verts[at + 1] + ny * bend;
                    at += 2;
                }
            }
        }
        int k = 0;
        for (int ring = 0; ring < RINGS.length - 1; ring++) {
            for (int i = 0; i < around; i++) {
                short a = (short) (ring * around + i), b = (short) (ring * around + (i + 1) % around);
                short c = (short) (a + around), d = (short) (b + around);
                indices[k++] = a; indices[k++] = b; indices[k++] = c;
                indices[k++] = b; indices[k++] = d; indices[k++] = c;
            }
        }
    }
}

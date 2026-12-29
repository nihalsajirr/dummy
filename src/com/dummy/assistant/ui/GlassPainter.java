package com.dummy.assistant.ui;

import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Build;

/**
 * Draws one piece of glass using the blurred picture behind it, in five draw calls:
 * frosted body, lens rim, colour bleed, tint with reflection, edge highlight.
 * Gradients and the lens mesh are rebuilt only when the size changes. All colour comes
 * from the background; the only added light is white. The shadow is drawn by Android
 * from the view's elevation.
 */
public final class GlassPainter {
    private final Paint sample = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Paint sheet = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    private final Matrix glintMatrix = new Matrix();
    private final RectF r = new RectF();
    private final ColorMatrixColorFilter vivid;

    private BitmapShader shader;
    private Object shaderSource;
    private LensMesh mesh;
    private LinearGradient glintShader;
    private float builtW = -1, builtH = -1;
    private int builtTint;

    public GlassPainter() {
        ColorMatrix m = new ColorMatrix();
        m.setSaturation(1.45f);
        vivid = new ColorMatrixColorFilter(m);
    }

    private void build(float w, float h, float radius, float depth, float density, int tint) {
        builtW = w;
        builtH = h;
        builtTint = tint;
        mesh = new LensMesh(w, h, radius, depth);
        // tint and reflection in one pass: brighter along the top, a faint return at the bottom
        sheet.setColor(0xffffffff);
        sheet.setShader(new LinearGradient(0, 0, Math.min(w, h) * 0.3f, h,
                new int[]{over(0.15f, tint), over(0.05f, tint), over(0f, tint), over(0.07f, tint)},
                new float[]{0f, 0.22f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(Math.max(1f, 0.75f * density));
        edge.setColor(0xffffffff);
        edge.setShader(new LinearGradient(0, 0, Math.min(w, h * 2.2f), h,
                new int[]{0xb8ffffff, 0x2effffff, 0x14ffffff, 0x70ffffff},
                new float[]{0f, 0.32f, 0.68f, 1f}, Shader.TileMode.CLAMP));
        glintShader = new LinearGradient(-w * 0.25f, 0, w * 0.25f, h * 0.5f,
                new int[]{0x00ffffff, 0xccffffff, 0x00ffffff}, null, Shader.TileMode.CLAMP);
        glint.setStyle(Paint.Style.STROKE);
        glint.setStrokeWidth(1.4f * density);
        glint.setColor(0xffffffff);
    }

    /** A white layer of the given strength laid over a tint, as one colour. */
    private static int over(float white, int tint) {
        float under = (tint >>> 24) / 255f;
        float alpha = white + under * (1 - white);
        if (alpha <= 0) return 0x00ffffff;
        float keep = under * (1 - white) / alpha, add = white / alpha;
        int red = (int) (255 * add + ((tint >> 16) & 255) * keep);
        int green = (int) (255 * add + ((tint >> 8) & 255) * keep);
        int blue = (int) (255 * add + (tint & 255) * keep);
        return (int) (alpha * 255) << 24 | red << 16 | green << 8 | blue;
    }

    /**
     * @param x, y    where the glass is on the screen
     * @param w, h    its size
     * @param radius  corner radius
     * @param depth   width of the bending rim in pixels
     * @param tint    colour laid over the glass (white = clear, black = smoked)
     * @param sweep   position of a moving edge highlight from 0 to 1, or negative for none
     */
    public void draw(Canvas c, Backdrop source, float x, float y, float w, float h,
                     float radius, float depth, float density, int tint, float sweep) {
        if (w < 4 || h < 4) return;
        depth = Math.min(depth, Math.min(w, h) * 0.3f);
        radius = Math.min(radius, Math.min(w, h) / 2);
        if (w != builtW || h != builtH || tint != builtTint) build(w, h, radius, depth, density, tint);
        if (source.blurred() != shaderSource) {
            shaderSource = source.blurred();
            shader = new BitmapShader(source.blurred(), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        }
        // line the background up with the screen, then hand it to the paint
        float s = source.blurScale();
        matrix.setScale(s, s);
        matrix.postTranslate(-x, -y);
        shader.setLocalMatrix(matrix);
        sample.setShader(null);
        sample.setShader(shader);

        r.set(0, 0, w, h);
        sample.setStyle(Paint.Style.FILL);
        sample.setColorFilter(null);
        c.drawRoundRect(r, radius, radius, sample);

        // bending rim. Hardware canvases support this from Android 10; older phones keep the flat body.
        if (Build.VERSION.SDK_INT >= 29) {
            c.drawVertices(Canvas.VertexMode.TRIANGLES, mesh.verts.length, mesh.verts, 0,
                    mesh.samples, 0, null, 0, mesh.indices, 0, mesh.indices.length, sample);
        }

        sample.setStyle(Paint.Style.STROKE);
        sample.setStrokeWidth(2.5f * density);
        sample.setColorFilter(vivid);
        r.set(1.25f * density, 1.25f * density, w - 1.25f * density, h - 1.25f * density);
        c.drawRoundRect(r, radius - density, radius - density, sample);

        r.set(0, 0, w, h);
        c.drawRoundRect(r, radius, radius, sheet);

        float half = edge.getStrokeWidth() / 2;
        r.set(half, half, w - half, h - half);
        c.drawRoundRect(r, radius, radius, edge);

        if (sweep >= 0) {
            glintMatrix.setTranslate(-w * 0.4f + sweep * w * 1.8f, 0);
            glintShader.setLocalMatrix(glintMatrix);
            glint.setShader(null);
            glint.setShader(glintShader);
            c.drawRoundRect(r, radius, radius, glint);
        }
    }
}

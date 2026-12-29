package com.dummy.assistant.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** The chosen background: a colour, a preset scene or the user's picture. Saved between launches. */
public final class Appearance {
    public enum Mode { COLOUR, SCENE, PHOTO }

    private final Context context;
    private final GlassStage stage;
    private final SharedPreferences saved;
    private Bitmap thumbnail;

    public Appearance(Context context, GlassStage stage) {
        this.context = context;
        this.stage = stage;
        saved = context.getSharedPreferences("look", Context.MODE_PRIVATE);
    }

    public Mode mode() {
        String m = saved.getString("mode", null);
        if (m != null) {
            try { return Mode.valueOf(m); } catch (IllegalArgumentException e) { return Mode.COLOUR; }
        }
        // from version 0.3: keep a chosen picture, otherwise start from the new grey default
        return saved.getInt("backdrop", 0) == -1 && photoFile().exists() ? Mode.PHOTO : Mode.COLOUR;
    }

    public int colour() { return saved.getInt("colour", HexColour.GREY); }

    public int theme() {
        if (!saved.contains("theme")) return Themes.fromOldScene(saved.getInt("scene", 0));
        int t = saved.getInt("theme", 0);
        return t >= 0 && t < Themes.count() ? t : 0;
    }

    public boolean hasPhoto() { return photoFile().exists(); }

    private File photoFile() { return new File(context.getFilesDir(), "backdrop.jpg"); }

    /** Shows the saved choice. */
    public void restore() {
        Mode m = mode();
        if (m == Mode.PHOTO) {
            Bitmap photo = BitmapFactory.decodeFile(photoFile().getPath());
            if (photo != null) {
                stage.backdrop().showPhoto(photo);
                stage.backdropChanged();
                return;
            }
        }
        if (m == Mode.SCENE) stage.backdrop().showTheme(theme());
        else stage.backdrop().showColour(HexColour.readable(colour()));
        stage.backdropChanged();
    }

    public void useColour(int colour) {
        saved.edit().putString("mode", Mode.COLOUR.name()).putInt("colour", colour).apply();
        restore();
    }

    public void useTheme(int theme) {
        saved.edit().putString("mode", Mode.SCENE.name()).putInt("theme", theme).apply();
        restore();
    }

    public void usePhoto(Bitmap photo) {
        thumbnail = null;
        saved.edit().putString("mode", Mode.PHOTO.name()).apply();
        stage.backdrop().showPhoto(photo);
        stage.backdropChanged();
    }

    /** Deletes the private copy of the picture and returns to the chosen colour. */
    public void removePhoto() {
        thumbnail = null;
        photoFile().delete();
        if (mode() == Mode.PHOTO || !saved.contains("mode")) {
            saved.edit().putString("mode", Mode.COLOUR.name()).apply();
        }
        restore();
    }

    /** Default grey, no picture. */
    public void reset() {
        thumbnail = null;
        photoFile().delete();
        saved.edit().clear().apply();
        restore();
    }

    /** A small copy of the saved picture for the preview, or null. */
    public Bitmap thumbnail() {
        if (!hasPhoto()) return null;
        if (thumbnail != null) return thumbnail;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 8;
        thumbnail = BitmapFactory.decodeFile(photoFile().getPath(), options);
        return thumbnail;
    }

    /** Decodes a picked picture at about screen size and keeps a private copy. Null on failure. */
    public Bitmap importPhoto(Uri uri) {
        try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            InputStream in = context.getContentResolver().openInputStream(uri);
            try { BitmapFactory.decodeStream(in, null, options); } finally { in.close(); }
            int target = context.getResources().getDisplayMetrics().heightPixels;
            options.inSampleSize = 1;
            while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > target) {
                options.inSampleSize *= 2;
            }
            options.inJustDecodeBounds = false;
            in = context.getContentResolver().openInputStream(uri);
            Bitmap photo;
            try { photo = BitmapFactory.decodeStream(in, null, options); } finally { in.close(); }
            if (photo == null) return null;
            OutputStream out = new FileOutputStream(photoFile());
            try { photo.compress(Bitmap.CompressFormat.JPEG, 90, out); } finally { out.close(); }
            return photo;
        } catch (IOException e) {
            return null;
        } catch (RuntimeException e) {
            return null;
        }
    }
}

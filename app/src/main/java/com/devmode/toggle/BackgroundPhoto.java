package com.devmode.toggle;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class BackgroundPhoto {
    // Serialize imports, resets and reloads even across activity recreation.
    static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final int MAX_EDGE = 2048;
    private final Context context;
    private final File photo;

    BackgroundPhoto(Context context) {
        this.context = context.getApplicationContext();
        photo = new File(context.getFilesDir(), "background");
    }

    Bitmap load() throws IOException {
        return photo.exists() ? decode(photo) : null;
    }

    void reset() throws IOException {
        if (photo.exists() && !photo.delete()) throw new IOException();
    }

    Bitmap replace(Uri source) throws IOException {
        File pending = File.createTempFile("photo", ".tmp", context.getFilesDir());
        try {
            try (InputStream in = context.getContentResolver().openInputStream(source);
                 FileOutputStream out = new FileOutputStream(pending)) {
                if (in == null) throw new IOException();
                byte[] buffer = new byte[16384];
                int count;
                while ((count = in.read(buffer)) != -1) {
                    out.write(buffer, 0, count);
                }
            }
            // Keep the previous photo until the new copy decodes successfully.
            Bitmap bitmap = decode(pending);
            if (!pending.renameTo(photo)) throw new IOException();
            return bitmap;
        } finally {
            pending.delete();
        }
    }

    private static Bitmap decode(File file) throws IOException {
        if (Build.VERSION.SDK_INT >= 28) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(file), (decoder, info, src) -> {
                int edge = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                decoder.setTargetSampleSize(Math.max(1, (int) Math.ceil(edge / (double) MAX_EDGE)));
            });
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), options);
        options.inJustDecodeBounds = false;
        options.inSampleSize = 1;
        while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > MAX_EDGE) {
            options.inSampleSize *= 2;
        }
        Bitmap bitmap = BitmapFactory.decodeFile(file.getPath(), options);
        if (bitmap == null) throw new IOException();
        return bitmap;
    }
}

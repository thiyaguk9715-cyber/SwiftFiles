package com.swiftfiles.app;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ThumbLoader {
    private static final int MAX_THUMB_PX = 160;
    private final LruCache<String, Bitmap> cache;
    private final ExecutorService executor = Executors.newFixedThreadPool(3);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public ThumbLoader() {
        int maxKb = (int) (Runtime.getRuntime().maxMemory() / 1024L);
        int cacheKb = Math.min(16 * 1024, Math.max(4 * 1024, maxKb / 12));
        cache = new LruCache<String, Bitmap>(cacheKb) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount() / 1024;
            }
        };
    }

    public void load(FileItem item, ImageView target) {
        String key = item.path + ":" + item.lastModified;
        target.setTag(key);
        Bitmap cached = cache.get(key);
        if (cached != null && !cached.isRecycled()) {
            target.setImageBitmap(cached);
            return;
        }
        target.setImageDrawable(null);
        executor.execute(() -> {
            Bitmap bmp = item.isVideo() ? decodeVideoThumb(item.file) : decodeImageThumb(item.file, MAX_THUMB_PX);
            if (bmp == null) return;
            cache.put(key, bmp);
            mainHandler.post(() -> {
                if (key.equals(target.getTag())) {
                    target.setImageBitmap(bmp);
                }
            });
        });
    }

    public static Bitmap decodeImageThumb(File file, int maxSize) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

            int sample = 1;
            int maxDim = Math.max(bounds.outWidth, bounds.outHeight);
            while (maxDim / sample > maxSize) {
                sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Bitmap decodeVideoThumb(File file) {
        MediaMetadataRetriever mmr = new MediaMetadataRetriever();
        try {
            mmr.setDataSource(file.getAbsolutePath());
            Bitmap frame = mmr.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            if (frame == null) return null;
            int w = frame.getWidth();
            int h = frame.getHeight();
            float scale = Math.min((float) MAX_THUMB_PX / w, (float) MAX_THUMB_PX / h);
            if (scale < 1f) {
                Bitmap scaled = Bitmap.createScaledBitmap(frame, Math.max(1, (int) (w * scale)), Math.max(1, (int) (h * scale)), true);
                if (scaled != frame) frame.recycle();
                return scaled;
            }
            return frame;
        } catch (Throwable ignored) {
            return null;
        } finally {
            try {
                mmr.release();
            } catch (Throwable ignored) {}
        }
    }

    public void shutdown() {
        executor.shutdownNow();
        cache.evictAll();
    }
}

package com.swiftfiles.app;

import android.os.StatFs;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

public class StorageAnalyzer {
    public static class CategoryStat {
        public final String name;
        public long bytes;
        public int count;

        public CategoryStat(String name) {
            this.name = name;
        }
    }

    public static class Report {
        public long totalBytes;
        public long freeBytes;
        public long usedBytes;
        public long scannedBytes;
        public int totalFiles;
        public int totalFolders;
        public final Map<String, CategoryStat> categories = new LinkedHashMap<>();
        public final List<File> largestFiles = new ArrayList<>();
    }

    public static Report analyze(File root, AtomicBoolean cancelled) {
        Report r = new Report();
        try {
            StatFs stat = new StatFs(root.getAbsolutePath());
            r.totalBytes = stat.getTotalBytes();
            r.freeBytes = stat.getAvailableBytes();
            r.usedBytes = Math.max(0L, r.totalBytes - r.freeBytes);
        } catch (Exception ignored) {}

        String[] cats = {
                FileItem.CAT_IMAGES, FileItem.CAT_VIDEOS, FileItem.CAT_AUDIO,
                FileItem.CAT_DOCS, FileItem.CAT_ARCHIVES, FileItem.CAT_APKS, FileItem.CAT_OTHER
        };
        for (String c : cats) {
            r.categories.put(c, new CategoryStat(c));
        }

        List<File> topFiles = new ArrayList<>();
        ArrayDeque<File> stack = new ArrayDeque<>();
        stack.push(root);

        while (!stack.isEmpty() && !cancelled.get()) {
            File current = stack.pop();
            File[] children = current.listFiles();
            if (children == null) continue;
            for (File f : children) {
                if (cancelled.get()) break;
                String name = f.getName();
                if (f.isDirectory()) {
                    if (TrashManager.TRASH_DIR_NAME.equals(name)) continue;
                    // Skip Android/data & Android/obb restrictions softly
                    r.totalFolders++;
                    stack.push(f);
                } else {
                    long len = f.length();
                    r.totalFiles++;
                    r.scannedBytes += len;
                    String ext = FileItem.extractExtension(name);
                    String cat = FileItem.detectCategory(ext, FileItem.detectMime(ext));
                    CategoryStat stat = r.categories.get(cat);
                    if (stat != null) {
                        stat.bytes += len;
                        stat.count++;
                    }
                    if (len > 1024L * 1024L) { // Track files > 1 MB
                        topFiles.add(f);
                    }
                }
            }
        }

        Collections.sort(topFiles, (a, b) -> Long.compare(b.length(), a.length()));
        int limit = Math.min(20, topFiles.size());
        for (int i = 0; i < limit; i++) {
            r.largestFiles.add(topFiles.get(i));
        }
        return r;
    }
}

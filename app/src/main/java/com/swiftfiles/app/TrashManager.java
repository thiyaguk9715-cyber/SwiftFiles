package com.swiftfiles.app;

import android.content.Context;
import android.os.Environment;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public class TrashManager {
    public static final String TRASH_DIR_NAME = ".SwiftFilesTrash";
    private static final String INDEX_FILE = "trash_index.json";

    public static class TrashEntry {
        public final String id;
        public final String originalName;
        public final String originalPath;
        public final String trashPath;
        public final boolean directory;
        public final long size;
        public final long deletedAt;

        public TrashEntry(String id, String originalName, String originalPath,
                          String trashPath, boolean directory, long size, long deletedAt) {
            this.id = id;
            this.originalName = originalName;
            this.originalPath = originalPath;
            this.trashPath = trashPath;
            this.directory = directory;
            this.size = size;
            this.deletedAt = deletedAt;
        }
    }

    private final Context context;

    public TrashManager(Context context) {
        this.context = context.getApplicationContext();
    }

    private File getTrashDir(File source) {
        File extRoot = Environment.getExternalStorageDirectory();
        if (extRoot != null && source != null && FileOps.isSameOrSubpath(extRoot, source)) {
            File extTrash = new File(extRoot, TRASH_DIR_NAME);
            if (extTrash.exists() || extTrash.mkdirs()) {
                createNoMedia(extTrash);
                return extTrash;
            }
        }
        File fallback = new File(context.getFilesDir(), "trash");
        if (!fallback.exists()) {
            //noinspection ResultOfMethodCallIgnored
            fallback.mkdirs();
        }
        return fallback;
    }

    private void createNoMedia(File dir) {
        File noMedia = new File(dir, ".nomedia");
        if (!noMedia.exists()) {
            try {
                //noinspection ResultOfMethodCallIgnored
                noMedia.createNewFile();
            } catch (IOException ignored) {}
        }
    }

    private File getIndexFile() {
        return new File(context.getFilesDir(), INDEX_FILE);
    }

    public synchronized List<TrashEntry> listEntries() {
        List<TrashEntry> list = new ArrayList<>();
        File index = getIndexFile();
        if (!index.exists()) return list;
        boolean changed = false;
        try (FileInputStream in = new FileInputStream(index)) {
            byte[] buf = new byte[(int) index.length()];
            int read = in.read(buf);
            if (read <= 0) return list;
            JSONArray arr = new JSONArray(new String(buf, 0, read, StandardCharsets.UTF_8));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String trashPath = o.optString("trashPath", "");
                if (!new File(trashPath).exists()) {
                    changed = true;
                    continue;
                }
                list.add(new TrashEntry(
                        o.optString("id"),
                        o.optString("originalName"),
                        o.optString("originalPath"),
                        trashPath,
                        o.optBoolean("directory"),
                        o.optLong("size"),
                        o.optLong("deletedAt")
                ));
            }
        } catch (Exception ignored) {
            return list;
        }
        if (changed) saveEntries(list);
        Collections.sort(list, (a, b) -> Long.compare(b.deletedAt, a.deletedAt));
        return list;
    }

    private synchronized void saveEntries(List<TrashEntry> list) {
        JSONArray arr = new JSONArray();
        try {
            for (TrashEntry e : list) {
                JSONObject o = new JSONObject();
                o.put("id", e.id);
                o.put("originalName", e.originalName);
                o.put("originalPath", e.originalPath);
                o.put("trashPath", e.trashPath);
                o.put("directory", e.directory);
                o.put("size", e.size);
                o.put("deletedAt", e.deletedAt);
                arr.put(o);
            }
            try (FileOutputStream out = new FileOutputStream(getIndexFile())) {
                out.write(arr.toString().getBytes(StandardCharsets.UTF_8));
                out.flush();
            }
        } catch (Exception ignored) {}
    }

    public synchronized TrashEntry moveToTrash(File source) throws IOException {
        if (source == null || !source.exists()) {
            throw new IOException("File not found");
        }
        File extRoot = Environment.getExternalStorageDirectory();
        if (extRoot != null && FileOps.isSameOrSubpath(new File(extRoot, TRASH_DIR_NAME), source)) {
            if (!FileOps.deleteRecursive(source)) {
                throw new IOException("Cannot delete item from trash");
            }
            return null;
        }

        File trashDir = getTrashDir(source);
        String id = UUID.randomUUID().toString();
        boolean isDir = source.isDirectory();
        long size = FileOps.computeSize(source);
        File target = new File(trashDir, id + "_" + source.getName());

        if (!source.renameTo(target)) {
            File copied = FileOps.copy(source, trashDir, null);
            if (!copied.renameTo(target)) {
                target = copied;
            }
            if (!FileOps.deleteRecursive(source)) {
                throw new IOException("Could not remove original after trashing");
            }
        }

        TrashEntry entry = new TrashEntry(
                id,
                source.getName(),
                source.getAbsolutePath(),
                target.getAbsolutePath(),
                isDir,
                size,
                System.currentTimeMillis()
        );
        List<TrashEntry> all = listEntries();
        all.add(0, entry);
        saveEntries(all);
        return entry;
    }

    public synchronized File restore(TrashEntry entry) throws IOException {
        File trashFile = new File(entry.trashPath);
        if (!trashFile.exists()) {
            removeEntryById(entry.id);
            throw new IOException("Trash file no longer exists");
        }
        File originalFile = new File(entry.originalPath);
        File parentDir = originalFile.getParentFile();
        if (parentDir == null) {
            parentDir = Environment.getExternalStorageDirectory();
        }
        if (!parentDir.exists() && !parentDir.mkdirs()) {
            throw new IOException("Cannot recreate original folder");
        }
        File dest = FileOps.uniqueTarget(parentDir, entry.originalName);
        if (!trashFile.renameTo(dest)) {
            FileOps.copy(trashFile, parentDir, null);
            FileOps.deleteRecursive(trashFile);
        }
        removeEntryById(entry.id);
        return dest;
    }

    public synchronized boolean deletePermanently(TrashEntry entry) {
        boolean deleted = FileOps.deleteRecursive(new File(entry.trashPath));
        removeEntryById(entry.id);
        return deleted;
    }

    public synchronized int emptyTrash() {
        List<TrashEntry> all = listEntries();
        int count = 0;
        for (TrashEntry e : all) {
            if (FileOps.deleteRecursive(new File(e.trashPath))) {
                count++;
            }
        }
        saveEntries(new ArrayList<>());
        return count;
    }

    public synchronized long totalSize() {
        long total = 0L;
        for (TrashEntry e : listEntries()) {
            total += e.size;
        }
        return total;
    }

    public synchronized int count() {
        return listEntries().size();
    }

    private void removeEntryById(String id) {
        List<TrashEntry> all = listEntries();
        List<TrashEntry> keep = new ArrayList<>();
        for (TrashEntry e : all) {
            if (!e.id.equals(id)) keep.add(e);
        }
        saveEntries(keep);
    }
}

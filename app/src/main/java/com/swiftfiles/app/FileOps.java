package com.swiftfiles.app;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public final class FileOps {
    private static final int BUFFER_SIZE = 32768;

    public interface Progress {
        void onUpdate(String itemName);
        boolean isCancelled();
    }

    private FileOps() {}

    public static File uniqueTarget(File dir, String name) {
        File candidate = new File(dir, name);
        if (!candidate.exists()) return candidate;

        String base = name;
        String ext = "";
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            base = name.substring(0, dot);
            ext = name.substring(dot);
        }
        int i = 1;
        while (candidate.exists()) {
            candidate = new File(dir, base + " (" + i + ")" + ext);
            i++;
        }
        return candidate;
    }

    public static boolean isSameOrSubpath(File potentialParent, File target) {
        try {
            String p = potentialParent.getCanonicalPath();
            String t = target.getCanonicalPath();
            if (p.equals(t)) return true;
            if (!p.endsWith(File.separator)) p += File.separator;
            return t.startsWith(p);
        } catch (IOException e) {
            return false;
        }
    }

    public static File copy(File src, File destDir, Progress progress) throws IOException {
        if (!destDir.exists() && !destDir.mkdirs()) {
            throw new IOException("Cannot create destination folder");
        }
        if (src.isDirectory() && isSameOrSubpath(src, destDir)) {
            throw new IOException("Cannot copy a folder into itself");
        }
        File target = uniqueTarget(destDir, src.getName());
        copyInternal(src, target, progress);
        return target;
    }

    private static void copyInternal(File src, File dest, Progress progress) throws IOException {
        if (progress != null && progress.isCancelled()) {
            throw new IOException("Operation cancelled");
        }
        if (src.isDirectory()) {
            if (!dest.exists() && !dest.mkdirs()) {
                throw new IOException("Cannot create folder: " + dest.getName());
            }
            File[] children = src.listFiles();
            if (children != null) {
                for (File child : children) {
                    copyInternal(child, new File(dest, child.getName()), progress);
                }
            }
        } else {
            if (progress != null) progress.onUpdate(src.getName());
            copyFileStream(src, dest);
        }
    }

    public static void copyFileStream(File src, File dest) throws IOException {
        File parent = dest.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Cannot create parent folder");
        }
        boolean ok = false;
        try (InputStream in = new FileInputStream(src);
             OutputStream out = new FileOutputStream(dest)) {
            byte[] buf = new byte[BUFFER_SIZE];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            out.flush();
            ok = true;
        } finally {
            if (!ok && dest.exists()) {
                //noinspection ResultOfMethodCallIgnored
                dest.delete();
            }
        }
    }

    public static File move(File src, File destDir, Progress progress) throws IOException {
        if (!destDir.exists() && !destDir.mkdirs()) {
            throw new IOException("Cannot create destination folder");
        }
        if (src.isDirectory() && isSameOrSubpath(src, destDir)) {
            throw new IOException("Cannot move a folder into itself");
        }
        File target = uniqueTarget(destDir, src.getName());
        if (src.renameTo(target)) {
            if (progress != null) progress.onUpdate(src.getName());
            return target;
        }
        copyInternal(src, target, progress);
        if (!deleteRecursive(src)) {
            throw new IOException("Copied but could not remove original: " + src.getName());
        }
        return target;
    }

    public static boolean deleteRecursive(File file) {
        if (file == null || !file.exists()) return true;
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    if (!deleteRecursive(child)) return false;
                }
            }
        }
        return file.delete();
    }

    public static long computeSize(File file) {
        if (file == null || !file.exists()) return 0L;
        if (file.isFile()) return file.length();
        long total = 0L;
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                total += computeSize(child);
            }
        }
        return total;
    }

    public static int countFiles(File file) {
        if (file == null || !file.exists()) return 0;
        if (file.isFile()) return 1;
        int total = 0;
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                total += countFiles(child);
            }
        }
        return total;
    }

    public static boolean isValidName(String name) {
        if (name == null) return false;
        String trimmed = name.trim();
        if (trimmed.isEmpty() || ".".equals(trimmed) || "..".equals(trimmed)) return false;
        return !trimmed.contains("/") && !trimmed.contains("\\") && !trimmed.contains("\0");
    }
}

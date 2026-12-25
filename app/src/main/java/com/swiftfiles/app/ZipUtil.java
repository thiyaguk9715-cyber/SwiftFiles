package com.swiftfiles.app;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public final class ZipUtil {
    private static final int BUFFER_SIZE = 32768;

    private ZipUtil() {}

    public static void compress(List<File> sources, File outputZip, FileOps.Progress progress) throws IOException {
        boolean success = false;
        try (ZipOutputStream zos = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(outputZip)))) {
            for (File src : sources) {
                if (progress != null && progress.isCancelled()) {
                    throw new IOException("Compression cancelled");
                }
                if (src.isDirectory()) {
                    addDirectory(zos, src, src.getName(), progress);
                } else if (src.isFile()) {
                    addFile(zos, src, src.getName(), progress);
                }
            }
            zos.finish();
            success = true;
        } finally {
            if (!success && outputZip.exists()) {
                //noinspection ResultOfMethodCallIgnored
                outputZip.delete();
            }
        }
    }

    private static void addDirectory(ZipOutputStream zos, File dir, String entryPrefix, FileOps.Progress progress) throws IOException {
        if (progress != null && progress.isCancelled()) {
            throw new IOException("Compression cancelled");
        }
        File[] children = dir.listFiles();
        if (children == null || children.length == 0) {
            ZipEntry emptyDir = new ZipEntry(entryPrefix.endsWith("/") ? entryPrefix : entryPrefix + "/");
            zos.putNextEntry(emptyDir);
            zos.closeEntry();
            return;
        }
        for (File child : children) {
            String path = entryPrefix + "/" + child.getName();
            if (child.isDirectory()) {
                addDirectory(zos, child, path, progress);
            } else if (child.isFile()) {
                addFile(zos, child, path, progress);
            }
        }
    }

    private static void addFile(ZipOutputStream zos, File file, String entryName, FileOps.Progress progress) throws IOException {
        if (progress != null && progress.isCancelled()) {
            throw new IOException("Compression cancelled");
        }
        if (progress != null) progress.onUpdate(file.getName());
        ZipEntry entry = new ZipEntry(entryName);
        entry.setTime(file.lastModified());
        zos.putNextEntry(entry);
        try (BufferedInputStream bis = new BufferedInputStream(new FileInputStream(file), BUFFER_SIZE)) {
            byte[] buf = new byte[BUFFER_SIZE];
            int n;
            while ((n = bis.read(buf)) != -1) {
                zos.write(buf, 0, n);
            }
        }
        zos.closeEntry();
    }

    public static File extract(File zipFile, File destDir, FileOps.Progress progress) throws IOException {
        if (!destDir.exists() && !destDir.mkdirs()) {
            throw new IOException("Cannot create extraction folder");
        }
        String canonicalDest = destDir.getCanonicalPath();
        if (!canonicalDest.endsWith(File.separator)) {
            canonicalDest += File.separator;
        }

        try (ZipInputStream zis = new ZipInputStream(new BufferedInputStream(new FileInputStream(zipFile), BUFFER_SIZE))) {
            ZipEntry entry;
            byte[] buf = new byte[BUFFER_SIZE];
            while ((entry = zis.getNextEntry()) != null) {
                if (progress != null && progress.isCancelled()) {
                    throw new IOException("Extraction cancelled");
                }
                File target = new File(destDir, entry.getName());
                String canonicalTarget = target.getCanonicalPath();
                // Protect against Zip-Slip path traversal
                if (!canonicalTarget.equals(destDir.getCanonicalPath()) && !canonicalTarget.startsWith(canonicalDest)) {
                    throw new IOException("Blocked unsafe zip entry: " + entry.getName());
                }
                if (progress != null) progress.onUpdate(target.getName());
                if (entry.isDirectory()) {
                    if (!target.exists() && !target.mkdirs()) {
                        throw new IOException("Cannot create directory: " + target.getName());
                    }
                } else {
                    File parent = target.getParentFile();
                    if (parent != null && !parent.exists() && !parent.mkdirs()) {
                        throw new IOException("Cannot create directory: " + parent.getName());
                    }
                    try (BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream(target), BUFFER_SIZE)) {
                        int n;
                        while ((n = zis.read(buf)) != -1) {
                            bos.write(buf, 0, n);
                        }
                        bos.flush();
                    }
                }
                zis.closeEntry();
            }
        }
        return destDir;
    }
}

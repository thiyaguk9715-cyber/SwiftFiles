package com.swiftfiles.app;

import android.webkit.MimeTypeMap;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class FileItem {
    public static final String CAT_ALL = "All";
    public static final String CAT_IMAGES = "Images";
    public static final String CAT_VIDEOS = "Videos";
    public static final String CAT_AUDIO = "Audio";
    public static final String CAT_DOCS = "Docs";
    public static final String CAT_ARCHIVES = "Archives";
    public static final String CAT_APKS = "APKs";
    public static final String CAT_OTHER = "Other";

    public final File file;
    public final String name;
    public final String path;
    public final boolean directory;
    public final long size;
    public final long lastModified;
    public final int childCount;
    public final String extension;
    public final String mime;
    public final String category;

    public FileItem(File f) {
        this.file = f;
        this.name = f.getName().isEmpty() ? f.getAbsolutePath() : f.getName();
        this.path = f.getAbsolutePath();
        this.directory = f.isDirectory();
        this.lastModified = f.lastModified();
        if (directory) {
            this.size = 0L;
            String[] children = f.list();
            this.childCount = children != null ? children.length : 0;
            this.extension = "";
            this.mime = "inode/directory";
            this.category = CAT_OTHER;
        } else {
            this.size = f.length();
            this.childCount = 0;
            this.extension = extractExtension(this.name);
            this.mime = detectMime(this.extension);
            this.category = detectCategory(this.extension, this.mime);
        }
    }

    public static String extractExtension(String name) {
        int dot = name.lastIndexOf('.');
        if (dot <= 0 || dot == name.length() - 1) return "";
        return name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    public static String detectMime(String ext) {
        if (ext == null || ext.isEmpty()) return "application/octet-stream";
        switch (ext) {
            case "md":
            case "log":
            case "ini":
            case "cfg":
            case "conf":
            case "gradle":
            case "properties":
            case "kt":
            case "java":
            case "py":
            case "js":
            case "ts":
            case "c":
            case "cpp":
            case "h":
            case "sh":
            case "yaml":
            case "yml":
            case "toml":
                return "text/plain";
            case "json":
                return "application/json";
            case "apk":
                return "application/vnd.android.package-archive";
            case "zip":
                return "application/zip";
            case "7z":
                return "application/x-7z-compressed";
            case "rar":
                return "application/vnd.rar";
            default: {
                String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
                return mime != null ? mime : "application/octet-stream";
            }
        }
    }

    public static String detectCategory(String ext, String mime) {
        if (mime.startsWith("image/")) return CAT_IMAGES;
        if (mime.startsWith("video/")) return CAT_VIDEOS;
        if (mime.startsWith("audio/")) return CAT_AUDIO;
        switch (ext) {
            case "jpg":
            case "jpeg":
            case "png":
            case "gif":
            case "webp":
            case "bmp":
            case "heic":
            case "svg":
                return CAT_IMAGES;
            case "mp4":
            case "mkv":
            case "avi":
            case "mov":
            case "wmv":
            case "webm":
            case "3gp":
                return CAT_VIDEOS;
            case "mp3":
            case "wav":
            case "flac":
            case "m4a":
            case "ogg":
            case "aac":
            case "opus":
                return CAT_AUDIO;
            case "pdf":
            case "doc":
            case "docx":
            case "xls":
            case "xlsx":
            case "ppt":
            case "pptx":
            case "txt":
            case "csv":
            case "md":
            case "json":
            case "xml":
            case "html":
            case "log":
            case "rtf":
                return CAT_DOCS;
            case "zip":
            case "rar":
            case "7z":
            case "tar":
            case "gz":
            case "bz2":
            case "xz":
                return CAT_ARCHIVES;
            case "apk":
            case "xapk":
            case "apks":
                return CAT_APKS;
            default:
                if (mime.startsWith("text/")) return CAT_DOCS;
                return CAT_OTHER;
        }
    }

    public boolean isZip() {
        return "zip".equals(extension);
    }

    public boolean isImage() {
        return CAT_IMAGES.equals(category) && !"svg".equals(extension);
    }

    public boolean isVideo() {
        return CAT_VIDEOS.equals(category);
    }

    public boolean isTextPreviewable() {
        if (directory) return false;
        if (mime.startsWith("text/") || "application/json".equals(mime)) return true;
        switch (extension) {
            case "txt":
            case "md":
            case "log":
            case "json":
            case "xml":
            case "html":
            case "htm":
            case "css":
            case "js":
            case "ts":
            case "java":
            case "kt":
            case "py":
            case "c":
            case "cpp":
            case "h":
            case "sh":
            case "csv":
            case "ini":
            case "cfg":
            case "conf":
            case "yaml":
            case "yml":
            case "gradle":
            case "properties":
            case "sql":
            case "toml":
                return true;
            default:
                return false;
        }
    }

    public String badge() {
        if (directory) return "DIR";
        if (extension.isEmpty()) return "FILE";
        return extension.length() > 4
                ? extension.substring(0, 4).toUpperCase(Locale.ROOT)
                : extension.toUpperCase(Locale.ROOT);
    }

    public static String formatSize(long bytes) {
        if (bytes < 0) return "0 B";
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024L * 1024L) {
            return String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0);
        }
        if (bytes < 1024L * 1024L * 1024L) {
            return String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0));
        }
        return String.format(Locale.ROOT, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0));
    }

    public static String formatDate(long millis) {
        if (millis <= 0) return "Unknown";
        return new SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.ROOT).format(new Date(millis));
    }

    public static String formatShortDate(long millis) {
        if (millis <= 0) return "";
        return new SimpleDateFormat("dd MMM", Locale.ROOT).format(new Date(millis));
    }
}

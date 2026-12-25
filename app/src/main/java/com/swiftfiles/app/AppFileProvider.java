package com.swiftfiles.app;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

/**
 * Minimal zero-dependency ContentProvider to share/open local files safely on Android 7+.
 */
public class AppFileProvider extends ContentProvider {
    public static final String AUTHORITY = "com.swiftfiles.app.fileprovider";

    public static Uri uriForFile(File file) {
        return new Uri.Builder()
                .scheme("content")
                .authority(AUTHORITY)
                .appendPath("file")
                .appendQueryParameter("path", file.getAbsolutePath())
                .build();
    }

    private File resolveSafeFile(Uri uri) throws FileNotFoundException {
        if (uri == null) throw new FileNotFoundException("Null URI");
        String path = uri.getQueryParameter("path");
        if (path == null || path.isEmpty()) {
            throw new FileNotFoundException("Missing path");
        }
        File file = new File(path);
        try {
            String canonical = file.getCanonicalPath();
            Context ctx = getContext();
            boolean allowed = false;
            File ext = Environment.getExternalStorageDirectory();
            if (ext != null && isInside(ext.getCanonicalPath(), canonical)) allowed = true;
            if (!allowed && ctx != null) {
                if (isInside(ctx.getFilesDir().getCanonicalPath(), canonical)) allowed = true;
                if (isInside(ctx.getCacheDir().getCanonicalPath(), canonical)) allowed = true;
                File extFiles = ctx.getExternalFilesDir(null);
                if (extFiles != null && isInside(extFiles.getCanonicalPath(), canonical)) allowed = true;
            }
            if (!allowed) {
                throw new FileNotFoundException("Access denied outside allowed storage roots");
            }
            if (!file.exists() || !file.isFile()) {
                throw new FileNotFoundException("File not found");
            }
            return file;
        } catch (FileNotFoundException e) {
            throw e;
        } catch (IOException e) {
            throw new FileNotFoundException("Cannot resolve file");
        }
    }

    private boolean isInside(String rootCanonical, String targetCanonical) {
        String prefix = rootCanonical.endsWith(File.separator) ? rootCanonical : rootCanonical + File.separator;
        return targetCanonical.startsWith(prefix);
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        try {
            File file = resolveSafeFile(uri);
            String[] cols = projection != null ? projection : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
            MatrixCursor cursor = new MatrixCursor(cols, 1);
            Object[] row = new Object[cols.length];
            for (int i = 0; i < cols.length; i++) {
                if (OpenableColumns.DISPLAY_NAME.equals(cols[i])) {
                    row[i] = file.getName();
                } else if (OpenableColumns.SIZE.equals(cols[i])) {
                    row[i] = file.length();
                } else {
                    row[i] = null;
                }
            }
            cursor.addRow(row);
            return cursor;
        } catch (FileNotFoundException e) {
            return null;
        }
    }

    @Override
    public String getType(Uri uri) {
        try {
            File file = resolveSafeFile(uri);
            return FileItem.detectMime(FileItem.extractExtension(file.getName()));
        } catch (FileNotFoundException e) {
            return "application/octet-stream";
        }
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File file = resolveSafeFile(uri);
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("Read-only provider");
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Read-only provider");
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Read-only provider");
    }
}

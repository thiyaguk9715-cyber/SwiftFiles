package com.swiftfiles.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public final class FileDialogs {
    private static final int TEXT_PREVIEW_LIMIT = 200 * 1024;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService IO = Executors.newCachedThreadPool();

    private FileDialogs() {}

    public interface FileActionListener {
        void onOpenExternal(FileItem item);
        void onShare(FileItem item);
        void onNavigateTo(File dir);
        void onTrashChanged();
    }

    public static void showDetails(Activity activity, FileItem item, AppTheme theme) {
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = AppTheme.dp(activity, 20);
        box.setPadding(pad, AppTheme.dp(activity, 12), pad, AppTheme.dp(activity, 8));

        TextView sizeVal = addMetaRow(activity, box, theme, "Size",
                item.directory ? "Calculating..." : FileItem.formatSize(item.size) + " (" + item.size + " bytes)");
        addMetaRow(activity, box, theme, "Type", item.directory ? "Folder" : item.mime);
        addMetaRow(activity, box, theme, "Category", item.directory ? "Folder" : item.category);
        addMetaRow(activity, box, theme, "Modified", FileItem.formatDate(item.lastModified));
        addMetaRow(activity, box, theme, "Location", item.file.getParent() != null ? item.file.getParent() : "/");
        addMetaRow(activity, box, theme, "Permissions",
                (item.file.canRead() ? "Read" : "-") + " / " + (item.file.canWrite() ? "Write" : "-"));

        AlertDialog dialog = new AlertDialog.Builder(activity, theme.dialogThemeRes())
                .setTitle(item.name)
                .setView(box)
                .setNeutralButton("Copy Path", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("Path", item.path));
                        Toast.makeText(activity, "Path copied", Toast.LENGTH_SHORT).show();
                    }
                })
                .setPositiveButton("Close", null)
                .show();

        if (item.directory) {
            IO.execute(() -> {
                long total = FileOps.computeSize(item.file);
                int count = FileOps.countFiles(item.file);
                MAIN.post(() -> {
                    if (dialog.isShowing()) {
                        sizeVal.setText(FileItem.formatSize(total) + "  (" + count + " files)");
                    }
                });
            });
        }
    }

    private static TextView addMetaRow(Context ctx, LinearLayout parent, AppTheme theme, String label, String value) {
        TextView k = new TextView(ctx);
        k.setText(label);
        k.setTextSize(11);
        k.setTextColor(theme.muted);
        k.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        parent.addView(k);

        TextView v = new TextView(ctx);
        v.setText(value);
        v.setTextSize(13);
        v.setTextColor(theme.text);
        v.setTextIsSelectable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = AppTheme.dp(ctx, 10);
        parent.addView(v, lp);
        return v;
    }

    public static void showImagePreview(Activity activity, FileItem item, AppTheme theme, FileActionListener listener) {
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(AppTheme.dp(activity, 12), AppTheme.dp(activity, 12), AppTheme.dp(activity, 12), AppTheme.dp(activity, 8));

        ImageView img = new ImageView(activity);
        img.setAdjustViewBounds(true);
        img.setScaleType(ImageView.ScaleType.FIT_CENTER);
        img.setMinimumHeight(AppTheme.dp(activity, 240));
        img.setMaxHeight(AppTheme.dp(activity, 460));
        img.setBackground(AppTheme.roundRect(activity, theme.surfaceAlt, 10));
        root.addView(img, new LinearLayout.LayoutParams(-1, -2));

        TextView info = new TextView(activity);
        info.setText(FileItem.formatSize(item.size) + "  •  " + FileItem.formatDate(item.lastModified));
        info.setTextColor(theme.muted);
        info.setTextSize(12);
        info.setGravity(Gravity.CENTER);
        info.setPadding(0, AppTheme.dp(activity, 8), 0, 0);
        root.addView(info);

        AlertDialog dialog = new AlertDialog.Builder(activity, theme.dialogThemeRes())
                .setTitle(item.name)
                .setView(root)
                .setNegativeButton("Close", null)
                .setNeutralButton("Share", (d, w) -> listener.onShare(item))
                .setPositiveButton("Open", (d, w) -> listener.onOpenExternal(item))
                .show();

        IO.execute(() -> {
            Bitmap bmp = ThumbLoader.decodeImageThumb(item.file, 1440);
            MAIN.post(() -> {
                if (!dialog.isShowing()) return;
                if (bmp != null) {
                    img.setImageBitmap(bmp);
                    info.setText(bmp.getWidth() + "×" + bmp.getHeight() + "  •  " + FileItem.formatSize(item.size));
                } else {
                    info.setText("Preview unavailable — tap Open to view externally");
                }
            });
        });
    }

    public static void showTextPreview(Activity activity, FileItem item, AppTheme theme, FileActionListener listener) {
        ScrollView sv = new ScrollView(activity);
        HorizontalScrollView hsv = new HorizontalScrollView(activity);
        TextView tv = new TextView(activity);
        tv.setText("Loading...");
        tv.setTextSize(12);
        tv.setTextColor(theme.text);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setTextIsSelectable(true);
        int pad = AppTheme.dp(activity, 14);
        tv.setPadding(pad, pad, pad, pad);
        hsv.addView(tv);
        sv.addView(hsv, new ViewGroup.LayoutParams(-1, AppTheme.dp(activity, 420)));

        final String[] loadedText = {""};

        AlertDialog dialog = new AlertDialog.Builder(activity, theme.dialogThemeRes())
                .setTitle(item.name)
                .setView(sv)
                .setNegativeButton("Close", null)
                .setNeutralButton("Copy", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText(item.name, loadedText[0]));
                        Toast.makeText(activity, "Copied to clipboard", Toast.LENGTH_SHORT).show();
                    }
                })
                .setPositiveButton("Open", (d, w) -> listener.onOpenExternal(item))
                .show();

        IO.execute(() -> {
            String result;
            boolean truncated = false;
            try (FileInputStream in = new FileInputStream(item.file)) {
                long len = Math.min(item.file.length(), TEXT_PREVIEW_LIMIT);
                truncated = item.file.length() > TEXT_PREVIEW_LIMIT;
                byte[] buf = new byte[(int) len];
                int read = 0;
                while (read < len) {
                    int n = in.read(buf, read, (int) len - read);
                    if (n < 0) break;
                    read += n;
                }
                result = new String(buf, 0, read, StandardCharsets.UTF_8);
                if (truncated) result += "\n\n... [Preview truncated at 200 KB — tap Open for full file]";
            } catch (Exception e) {
                result = "Could not read file: " + e.getMessage();
            }
            final String content = result;
            loadedText[0] = result;
            MAIN.post(() -> {
                if (dialog.isShowing()) tv.setText(content);
            });
        });
    }

    public static void showStorageAnalyzer(Activity activity, File root, AppTheme theme, FileActionListener listener) {
        AtomicBoolean cancelled = new AtomicBoolean(false);

        ScrollView scroll = new ScrollView(activity);
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        int pad = AppTheme.dp(activity, 18);
        body.setPadding(pad, AppTheme.dp(activity, 12), pad, pad);
        scroll.addView(body);

        ProgressBar spinner = new ProgressBar(activity);
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(-2, -2);
        spLp.gravity = Gravity.CENTER;
        spLp.topMargin = AppTheme.dp(activity, 20);
        spLp.bottomMargin = AppTheme.dp(activity, 12);
        body.addView(spinner, spLp);

        TextView scanning = new TextView(activity);
        scanning.setText("Scanning storage...");
        scanning.setTextColor(theme.muted);
        scanning.setGravity(Gravity.CENTER);
        body.addView(scanning);

        AlertDialog dialog = new AlertDialog.Builder(activity, theme.dialogThemeRes())
                .setTitle("Storage Analyzer")
                .setView(scroll)
                .setPositiveButton("Close", (d, w) -> cancelled.set(true))
                .setOnCancelListener(d -> cancelled.set(true))
                .show();

        IO.execute(() -> {
            StorageAnalyzer.Report report = StorageAnalyzer.analyze(root, cancelled);
            if (cancelled.get()) return;
            MAIN.post(() -> {
                if (!dialog.isShowing()) return;
                body.removeAllViews();

                // Disk summary card
                LinearLayout summary = new LinearLayout(activity);
                summary.setOrientation(LinearLayout.VERTICAL);
                summary.setBackground(AppTheme.roundRect(activity, theme.surfaceAlt, 12));
                int cp = AppTheme.dp(activity, 14);
                summary.setPadding(cp, cp, cp, cp);

                double usedPct = report.totalBytes > 0 ? (report.usedBytes * 100.0 / report.totalBytes) : 0;
                TextView pctText = new TextView(activity);
                pctText.setText(String.format(Locale.ROOT, "%.1f%% used  •  %s free", usedPct, FileItem.formatSize(report.freeBytes)));
                pctText.setTextSize(14);
                pctText.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                pctText.setTextColor(theme.text);
                summary.addView(pctText);

                TextView totalText = new TextView(activity);
                totalText.setText(FileItem.formatSize(report.usedBytes) + " of " + FileItem.formatSize(report.totalBytes)
                        + "  •  " + report.totalFiles + " files, " + report.totalFolders + " folders");
                totalText.setTextSize(12);
                totalText.setTextColor(theme.muted);
                LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(-1, -2);
                tLp.topMargin = AppTheme.dp(activity, 2);
                tLp.bottomMargin = AppTheme.dp(activity, 10);
                summary.addView(totalText, tLp);

                summary.addView(makeBar(activity, theme.border, usedPct > 85 ? theme.danger : theme.accent, (float) usedPct));
                body.addView(summary);

                // Category breakdown
                TextView catHeader = sectionTitle(activity, theme, "Categories");
                body.addView(catHeader);

                long denom = Math.max(1L, report.scannedBytes);
                for (Map.Entry<String, StorageAnalyzer.CategoryStat> e : report.categories.entrySet()) {
                    StorageAnalyzer.CategoryStat st = e.getValue();
                    float pct = (st.bytes * 100f) / denom;
                    LinearLayout row = new LinearLayout(activity);
                    row.setOrientation(LinearLayout.VERTICAL);
                    LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(-1, -2);
                    rLp.bottomMargin = AppTheme.dp(activity, 10);

                    LinearLayout top = new LinearLayout(activity);
                    TextView name = new TextView(activity);
                    name.setText(st.name + " (" + st.count + ")");
                    name.setTextSize(13);
                    name.setTextColor(theme.text);
                    top.addView(name, new LinearLayout.LayoutParams(0, -2, 1));

                    TextView sz = new TextView(activity);
                    sz.setText(FileItem.formatSize(st.bytes) + String.format(Locale.ROOT, "  %.0f%%", pct));
                    sz.setTextSize(12);
                    sz.setTextColor(theme.muted);
                    top.addView(sz);
                    row.addView(top);

                    View bar = makeBar(activity, theme.surfaceAlt, theme.categoryColor(st.name, false), pct);
                    LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(-1, AppTheme.dp(activity, 6));
                    bLp.topMargin = AppTheme.dp(activity, 4);
                    row.addView(bar, bLp);

                    body.addView(row, rLp);
                }

                // Largest files
                if (!report.largestFiles.isEmpty()) {
                    body.addView(sectionTitle(activity, theme, "Largest Files"));
                    int show = Math.min(10, report.largestFiles.size());
                    for (int i = 0; i < show; i++) {
                        File f = report.largestFiles.get(i);
                        LinearLayout itemRow = new LinearLayout(activity);
                        itemRow.setGravity(Gravity.CENTER_VERTICAL);
                        itemRow.setBackground(theme.rippleCard(activity, theme.surfaceAlt, 10));
                        int ip = AppTheme.dp(activity, 10);
                        itemRow.setPadding(ip, ip, ip, ip);

                        LinearLayout meta = new LinearLayout(activity);
                        meta.setOrientation(LinearLayout.VERTICAL);
                        TextView fn = new TextView(activity);
                        fn.setText(f.getName());
                        fn.setTextSize(13);
                        fn.setTextColor(theme.text);
                        fn.setSingleLine(true);
                        fn.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                        meta.addView(fn);

                        TextView fp = new TextView(activity);
                        fp.setText(f.getParent() != null ? f.getParent() : "");
                        fp.setTextSize(11);
                        fp.setTextColor(theme.muted);
                        fp.setSingleLine(true);
                        fp.setEllipsize(TextUtils.TruncateAt.START);
                        meta.addView(fp);
                        itemRow.addView(meta, new LinearLayout.LayoutParams(0, -2, 1));

                        TextView fs = new TextView(activity);
                        fs.setText(FileItem.formatSize(f.length()));
                        fs.setTextSize(12);
                        fs.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                        fs.setTextColor(theme.accent);
                        fs.setPadding(AppTheme.dp(activity, 8), 0, 0, 0);
                        itemRow.addView(fs);

                        itemRow.setOnClickListener(v -> {
                            dialog.dismiss();
                            if (f.getParentFile() != null) {
                                listener.onNavigateTo(f.getParentFile());
                            }
                        });

                        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                        lp.bottomMargin = AppTheme.dp(activity, 6);
                        body.addView(itemRow, lp);
                    }
                }
            });
        });
    }

    private static View makeBar(Context ctx, int trackColor, int fillColor, float pct) {
        LinearLayout track = new LinearLayout(ctx);
        track.setBackground(AppTheme.roundRect(ctx, trackColor, 6));
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setLayoutParams(new LinearLayout.LayoutParams(-1, AppTheme.dp(ctx, 8)));
        float clamped = Math.max(0f, Math.min(100f, pct));
        if (clamped > 0f) {
            View fill = new View(ctx);
            fill.setBackground(AppTheme.roundRect(ctx, fillColor, 6));
            track.addView(fill, new LinearLayout.LayoutParams(0, -1, clamped));
        }
        if (clamped < 100f) {
            View empty = new View(ctx);
            track.addView(empty, new LinearLayout.LayoutParams(0, -1, 100f - clamped));
        }
        return track;
    }

    private static TextView sectionTitle(Context ctx, AppTheme theme, String title) {
        TextView t = new TextView(ctx);
        t.setText(title);
        t.setTextSize(13);
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setTextColor(theme.accent);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = AppTheme.dp(ctx, 16);
        lp.bottomMargin = AppTheme.dp(ctx, 8);
        t.setLayoutParams(lp);
        return t;
    }

    public static void showTrashDialog(Activity activity, TrashManager trash, AppTheme theme, FileActionListener listener) {
        List<TrashManager.TrashEntry> entries = trash.listEntries();
        ScrollView scroll = new ScrollView(activity);
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        int pad = AppTheme.dp(activity, 16);
        body.setPadding(pad, AppTheme.dp(activity, 8), pad, pad);
        scroll.addView(body);

        long total = 0L;
        for (TrashManager.TrashEntry e : entries) total += e.size;

        AlertDialog.Builder builder = new AlertDialog.Builder(activity, theme.dialogThemeRes())
                .setTitle("Recycle Bin (" + entries.size() + " • " + FileItem.formatSize(total) + ")")
                .setView(scroll)
                .setPositiveButton("Close", null);

        AlertDialog[] holder = new AlertDialog[1];

        if (entries.isEmpty()) {
            TextView empty = new TextView(activity);
            empty.setText("Recycle Bin is empty.\nDeleted files appear here so you can restore them anytime.");
            empty.setTextColor(theme.muted);
            empty.setGravity(Gravity.CENTER);
            empty.setTextSize(13);
            empty.setPadding(pad, AppTheme.dp(activity, 28), pad, AppTheme.dp(activity, 28));
            body.addView(empty);
        } else {
            builder.setNegativeButton("Empty Trash", (d, w) -> {
                new AlertDialog.Builder(activity, theme.dialogThemeRes())
                        .setTitle("Empty Recycle Bin?")
                        .setMessage("All " + entries.size() + " items will be permanently deleted. This cannot be undone.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Delete All", (d2, w2) -> {
                            IO.execute(() -> {
                                trash.emptyTrash();
                                MAIN.post(() -> {
                                    Toast.makeText(activity, "Recycle Bin emptied", Toast.LENGTH_SHORT).show();
                                    listener.onTrashChanged();
                                });
                            });
                        })
                        .show();
            });

            for (TrashManager.TrashEntry e : entries) {
                LinearLayout row = new LinearLayout(activity);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setBackground(AppTheme.roundRect(activity, theme.surfaceAlt, 10));
                int rp = AppTheme.dp(activity, 12);
                row.setPadding(rp, rp, rp, rp);

                TextView name = new TextView(activity);
                name.setText((e.directory ? "[DIR] " : "") + e.originalName);
                name.setTextColor(theme.text);
                name.setTextSize(13);
                name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                name.setSingleLine(true);
                name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                row.addView(name);

                TextView meta = new TextView(activity);
                meta.setText(FileItem.formatSize(e.size) + "  •  " + FileItem.formatDate(e.deletedAt) + "\nFrom: " + e.originalPath);
                meta.setTextColor(theme.muted);
                meta.setTextSize(11);
                row.addView(meta);

                row.setOnClickListener(v -> {
                    String[] opts = {"Restore", "Delete Permanently"};
                    new AlertDialog.Builder(activity, theme.dialogThemeRes())
                            .setTitle(e.originalName)
                            .setItems(opts, (d, which) -> {
                                if (which == 0) {
                                    IO.execute(() -> {
                                        try {
                                            trash.restore(e);
                                            MAIN.post(() -> {
                                                Toast.makeText(activity, "Restored " + e.originalName, Toast.LENGTH_SHORT).show();
                                                listener.onTrashChanged();
                                                if (holder[0] != null) holder[0].dismiss();
                                                showTrashDialog(activity, trash, theme, listener);
                                            });
                                        } catch (Exception ex) {
                                            MAIN.post(() -> Toast.makeText(activity, "Restore failed: " + ex.getMessage(), Toast.LENGTH_SHORT).show());
                                        }
                                    });
                                } else {
                                    trash.deletePermanently(e);
                                    Toast.makeText(activity, "Deleted permanently", Toast.LENGTH_SHORT).show();
                                    listener.onTrashChanged();
                                    if (holder[0] != null) holder[0].dismiss();
                                    showTrashDialog(activity, trash, theme, listener);
                                }
                            })
                            .show();
                });

                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.bottomMargin = AppTheme.dp(activity, 8);
                body.addView(row, lp);
            }
        }

        holder[0] = builder.show();
    }
}

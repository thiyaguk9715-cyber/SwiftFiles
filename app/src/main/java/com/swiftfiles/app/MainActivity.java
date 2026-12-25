package com.swiftfiles.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class MainActivity extends Activity implements FileDialogs.FileActionListener {
    private static final int REQ_LEGACY_STORAGE = 101;
    private static final String PREFS = "swiftfiles_prefs";
    private static final String KEY_DARK = "dark_mode";
    private static final String KEY_GRID = "grid_mode";
    private static final String KEY_HIDDEN = "show_hidden";
    private static final String KEY_SORT_FIELD = "sort_field";
    private static final String KEY_SORT_ASC = "sort_asc";

    private static final int SORT_NAME = 0;
    private static final int SORT_DATE = 1;
    private static final int SORT_SIZE = 2;
    private static final int SORT_TYPE = 3;

    private static final String[] CATEGORIES = {
            FileItem.CAT_ALL, FileItem.CAT_IMAGES, FileItem.CAT_VIDEOS,
            FileItem.CAT_AUDIO, FileItem.CAT_DOCS, FileItem.CAT_ARCHIVES, FileItem.CAT_APKS
    };

    private SharedPreferences prefs;
    private AppTheme theme;
    private boolean darkMode = true;
    private boolean gridMode = false;
    private boolean showHidden = false;
    private int sortField = SORT_NAME;
    private boolean sortAsc = true;
    private String activeCategory = FileItem.CAT_ALL;
    private boolean searchVisible = false;

    private File rootDir;
    private File currentDir;
    private final List<FileItem> allItems = new ArrayList<>();
    private final List<FileItem> visibleItems = new ArrayList<>();
    private final Set<String> selectedPaths = new HashSet<>();
    private boolean selectionMode = false;

    private final List<File> clipboard = new ArrayList<>();
    private boolean clipboardMove = false;

    private TrashManager trashManager;
    private ThumbLoader thumbLoader;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    // UI references
    private LinearLayout rootLayout;
    private LinearLayout normalHeader;
    private LinearLayout selectionHeader;
    private TextView selectionCountTv;
    private LinearLayout searchContainer;
    private EditText searchInput;
    private LinearLayout storageBanner;
    private LinearLayout breadcrumbRow;
    private HorizontalScrollView breadcrumbScroll;
    private LinearLayout categoryRow;
    private TextView metaCountTv;
    private TextView sortBtn;
    private TextView trashBtn;
    private GridView fileGrid;
    private TextView emptyTv;
    private LinearLayout pasteBar;
    private TextView pasteInfoTv;
    private LinearLayout selectionBar;
    private FileAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        darkMode = prefs.getBoolean(KEY_DARK, true);
        gridMode = prefs.getBoolean(KEY_GRID, false);
        showHidden = prefs.getBoolean(KEY_HIDDEN, false);
        sortField = prefs.getInt(KEY_SORT_FIELD, SORT_NAME);
        sortAsc = prefs.getBoolean(KEY_SORT_ASC, true);

        theme = AppTheme.of(darkMode);
        trashManager = new TrashManager(this);
        thumbLoader = new ThumbLoader();
        rootDir = Environment.getExternalStorageDirectory();
        currentDir = rootDir;

        if (!hasStoragePermission()) {
            renderPermissionScreen();
        } else {
            buildUi();
            loadDirectory(currentDir);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (hasStoragePermission()) {
            if (fileGrid == null) {
                buildUi();
                loadDirectory(currentDir);
            } else {
                updateTrashBadge();
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        thumbLoader.shutdown();
        io.shutdownNow();
    }

    private boolean hasStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        }
        return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                i.setData(Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Exception e) {
                Intent i = new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION);
                startActivity(i);
            }
        } else {
            requestPermissions(new String[]{
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
            }, REQ_LEGACY_STORAGE);
        }
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] results) {
        super.onRequestPermissionsResult(req, perms, results);
        if (req == REQ_LEGACY_STORAGE && hasStoragePermission()) {
            buildUi();
            loadDirectory(currentDir);
        } else {
            toast("Storage permission is required to browse files");
        }
    }

    private void renderPermissionScreen() {
        theme.applySystemBars(this);
        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setGravity(Gravity.CENTER);
        screen.setBackgroundColor(theme.bg);
        int pad = dp(28);
        screen.setPadding(pad, pad, pad, pad);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setBackground(AppTheme.roundRectBorder(this, theme.surface, theme.border, 20, 1));
        int cp = dp(28);
        card.setPadding(cp, cp, cp, cp);

        TextView icon = new TextView(this);
        icon.setText("DIR");
        icon.setTextSize(15);
        icon.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        icon.setTextColor(theme.accent);
        icon.setGravity(Gravity.CENTER);
        icon.setBackground(AppTheme.roundRect(this, theme.accentSoft, 16));
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(58), dp(58));
        iLp.bottomMargin = dp(18);
        card.addView(icon, iLp);

        TextView title = makeText("SwiftFiles", 24, true, theme.text);
        card.addView(title);

        TextView desc = makeText("Grant storage access to browse, organize, compress, and manage all your device files offline.", 14, false, theme.muted);
        desc.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(-1, -2);
        dLp.topMargin = dp(10);
        dLp.bottomMargin = dp(24);
        card.addView(desc, dLp);

        TextView btn = new TextView(this);
        btn.setText("Allow Storage Access");
        btn.setTextSize(15);
        btn.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        btn.setTextColor(Color.WHITE);
        btn.setGravity(Gravity.CENTER);
        btn.setBackground(theme.rippleCard(this, theme.accent, 14));
        btn.setPadding(dp(20), dp(14), dp(20), dp(14));
        btn.setOnClickListener(v -> requestStoragePermission());
        card.addView(btn, new LinearLayout.LayoutParams(-1, -2));

        screen.addView(card, new LinearLayout.LayoutParams(-1, -2));
        setContentView(screen);
    }

    private void buildUi() {
        theme = AppTheme.of(darkMode);
        theme.applySystemBars(this);

        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setBackgroundColor(theme.bg);

        // Normal Header
        normalHeader = new LinearLayout(this);
        normalHeader.setGravity(Gravity.CENTER_VERTICAL);
        normalHeader.setPadding(dp(16), dp(10), dp(10), dp(6));

        TextView title = makeText("SwiftFiles", 22, true, theme.text);
        normalHeader.addView(title, new LinearLayout.LayoutParams(0, -2, 1));

        normalHeader.addView(iconBtn("Q", "Search", () -> toggleSearch()));
        normalHeader.addView(iconBtn(gridMode ? "≡" : "⊞", "Toggle View", this::toggleGridMode));
        normalHeader.addView(iconBtn(darkMode ? "☀" : "☾", "Toggle Theme", this::toggleTheme));
        normalHeader.addView(iconBtn("⋮", "More", this::showOverflowMenu));
        rootLayout.addView(normalHeader);

        // Selection Header (hidden unless multi-selecting)
        selectionHeader = new LinearLayout(this);
        selectionHeader.setGravity(Gravity.CENTER_VERTICAL);
        selectionHeader.setBackgroundColor(theme.accentSoft);
        selectionHeader.setPadding(dp(12), dp(10), dp(10), dp(10));
        selectionHeader.setVisibility(View.GONE);

        TextView closeSel = iconBtn("✕", "Cancel", this::exitSelectionMode);
        selectionHeader.addView(closeSel);

        selectionCountTv = makeText("0 selected", 17, true, theme.text);
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(0, -2, 1);
        scLp.leftMargin = dp(8);
        selectionHeader.addView(selectionCountTv, scLp);

        TextView selectAllBtn = pillBtn("All", theme.surface, theme.text, this::toggleSelectAll);
        selectionHeader.addView(selectAllBtn);
        rootLayout.addView(selectionHeader);

        // Expandable Search Container
        searchContainer = new LinearLayout(this);
        searchContainer.setPadding(dp(14), dp(4), dp(14), dp(8));
        searchContainer.setVisibility(searchVisible ? View.VISIBLE : View.GONE);

        searchInput = new EditText(this);
        searchInput.setSingleLine(true);
        searchInput.setHint("Search in this folder...");
        searchInput.setHintTextColor(theme.muted);
        searchInput.setTextColor(theme.text);
        searchInput.setTextSize(14);
        searchInput.setPadding(dp(14), dp(10), dp(14), dp(10));
        searchInput.setBackground(AppTheme.roundRectBorder(this, theme.surface, theme.border, 12, 1));
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { applyFilterAndSort(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        searchContainer.addView(searchInput, new LinearLayout.LayoutParams(-1, -2));
        rootLayout.addView(searchContainer);

        // Storage Summary Banner
        storageBanner = new LinearLayout(this);
        storageBanner.setOrientation(LinearLayout.VERTICAL);
        storageBanner.setBackground(theme.rippleCardBorder(this, theme.surface, theme.border, 14));
        storageBanner.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(-1, -2);
        sbLp.setMargins(dp(14), dp(2), dp(14), dp(8));
        storageBanner.setOnClickListener(v -> FileDialogs.showStorageAnalyzer(this, rootDir, theme, this));
        rootLayout.addView(storageBanner, sbLp);
        refreshStorageBanner();

        // Breadcrumb Navigation Bar
        breadcrumbScroll = new HorizontalScrollView(this);
        breadcrumbScroll.setHorizontalScrollBarEnabled(false);
        breadcrumbScroll.setPadding(dp(14), dp(2), dp(14), dp(6));
        breadcrumbRow = new LinearLayout(this);
        breadcrumbRow.setGravity(Gravity.CENTER_VERTICAL);
        breadcrumbScroll.addView(breadcrumbRow);
        rootLayout.addView(breadcrumbScroll);

        // Category Filter Chips
        HorizontalScrollView catScroll = new HorizontalScrollView(this);
        catScroll.setHorizontalScrollBarEnabled(false);
        catScroll.setPadding(dp(14), 0, dp(14), dp(8));
        categoryRow = new LinearLayout(this);
        categoryRow.setGravity(Gravity.CENTER_VERTICAL);
        catScroll.addView(categoryRow);
        rootLayout.addView(catScroll);
        renderCategories();

        // Compact Sub-toolbar (count, sort, trash, + folder)
        LinearLayout subBar = new LinearLayout(this);
        subBar.setGravity(Gravity.CENTER_VERTICAL);
        subBar.setPadding(dp(14), dp(2), dp(14), dp(8));

        metaCountTv = makeText("", 12, false, theme.muted);
        subBar.addView(metaCountTv, new LinearLayout.LayoutParams(0, -2, 1));

        sortBtn = pillBtn(sortLabel(), theme.surface, theme.text, this::showSortDialog);
        LinearLayout.LayoutParams sortLp = new LinearLayout.LayoutParams(-2, -2);
        sortLp.rightMargin = dp(6);
        subBar.addView(sortBtn, sortLp);

        trashBtn = pillBtn("Bin", theme.surface, theme.text, () -> FileDialogs.showTrashDialog(this, trashManager, theme, this));
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(-2, -2);
        trLp.rightMargin = dp(6);
        subBar.addView(trashBtn, trLp);

        TextView newFolderBtn = pillBtn("+ Dir", theme.accentSoft, theme.accent, this::showCreateFolderDialog);
        subBar.addView(newFolderBtn);
        rootLayout.addView(subBar);
        updateTrashBadge();

        // Hairline divider
        View div = new View(this);
        div.setBackgroundColor(theme.border);
        rootLayout.addView(div, new LinearLayout.LayoutParams(-1, 1));

        // File List / Grid Container (true ViewHolder recycling via GridView)
        LinearLayout contentFrame = new LinearLayout(this);
        contentFrame.setOrientation(LinearLayout.VERTICAL);

        emptyTv = makeText("Empty folder", 14, false, theme.muted);
        emptyTv.setGravity(Gravity.CENTER);
        emptyTv.setPadding(dp(20), dp(64), dp(20), dp(64));
        emptyTv.setVisibility(View.GONE);
        contentFrame.addView(emptyTv, new LinearLayout.LayoutParams(-1, -2));

        fileGrid = new GridView(this);
        fileGrid.setNumColumns(gridMode ? 3 : 1);
        fileGrid.setVerticalSpacing(dp(gridMode ? 8 : 2));
        fileGrid.setHorizontalSpacing(dp(gridMode ? 8 : 0));
        int listPad = dp(gridMode ? 12 : 8);
        fileGrid.setPadding(listPad, dp(8), listPad, dp(16));
        fileGrid.setClipToPadding(false);
        fileGrid.setSelector(android.R.color.transparent);
        fileGrid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        adapter = new FileAdapter();
        fileGrid.setAdapter(adapter);
        fileGrid.setOnItemClickListener((parent, view, pos, id) -> onItemClick(visibleItems.get(pos)));
        fileGrid.setOnItemLongClickListener((parent, view, pos, id) -> {
            onItemLongClick(visibleItems.get(pos));
            return true;
        });
        contentFrame.addView(fileGrid, new LinearLayout.LayoutParams(-1, 0, 1));

        rootLayout.addView(contentFrame, new LinearLayout.LayoutParams(-1, 0, 1));

        // Paste Clipboard Bar
        pasteBar = new LinearLayout(this);
        pasteBar.setGravity(Gravity.CENTER_VERTICAL);
        pasteBar.setBackgroundColor(theme.surface);
        pasteBar.setPadding(dp(14), dp(10), dp(14), dp(10));
        pasteBar.setVisibility(clipboard.isEmpty() ? View.GONE : View.VISIBLE);

        View pasteDiv = new View(this);
        pasteDiv.setBackgroundColor(theme.border);
        rootLayout.addView(pasteDiv, new LinearLayout.LayoutParams(-1, 1));

        pasteInfoTv = makeText("", 13, true, theme.text);
        pasteBar.addView(pasteInfoTv, new LinearLayout.LayoutParams(0, -2, 1));

        TextView cancelPaste = pillBtn("Cancel", theme.surfaceAlt, theme.muted, () -> {
            clipboard.clear();
            updateBottomBars();
        });
        LinearLayout.LayoutParams cpLp = new LinearLayout.LayoutParams(-2, -2);
        cpLp.rightMargin = dp(8);
        pasteBar.addView(cancelPaste, cpLp);

        TextView doPaste = pillBtn("Paste Here", theme.accent, Color.WHITE, this::executePaste);
        pasteBar.addView(doPaste);
        rootLayout.addView(pasteBar);

        // Multi-Select Batch Action Bar
        selectionBar = new LinearLayout(this);
        selectionBar.setGravity(Gravity.CENTER);
        selectionBar.setBackgroundColor(theme.surface);
        selectionBar.setPadding(dp(8), dp(8), dp(8), dp(10));
        selectionBar.setVisibility(selectionMode ? View.VISIBLE : View.GONE);

        selectionBar.addView(batchActionBtn("Copy", theme.text, () -> stageClipboard(selectedItems(), false)));
        selectionBar.addView(batchActionBtn("Move", theme.text, () -> stageClipboard(selectedItems(), true)));
        selectionBar.addView(batchActionBtn("ZIP", theme.warning, () -> showCompressDialog(selectedItems())));
        selectionBar.addView(batchActionBtn("Share", theme.accent, () -> shareMultiple(selectedItems())));
        selectionBar.addView(batchActionBtn("Delete", theme.danger, () -> confirmDelete(selectedItems())));
        rootLayout.addView(selectionBar);

        setContentView(rootLayout);
        renderBreadcrumbs();
        updateBottomBars();
    }

    private void refreshStorageBanner() {
        if (storageBanner == null || rootDir == null) return;
        storageBanner.removeAllViews();
        try {
            StatFs sf = new StatFs(rootDir.getAbsolutePath());
            long total = sf.getTotalBytes();
            long free = sf.getAvailableBytes();
            long used = Math.max(0L, total - free);
            float pct = total > 0 ? (used * 100f / total) : 0f;

            LinearLayout top = new LinearLayout(this);
            top.setGravity(Gravity.CENTER_VERTICAL);
            TextView lbl = makeText("Internal Storage", 13, true, theme.text);
            top.addView(lbl, new LinearLayout.LayoutParams(0, -2, 1));
            TextView val = makeText(FileItem.formatSize(used) + " / " + FileItem.formatSize(total) + "  ›", 12, false, theme.muted);
            top.addView(val);
            storageBanner.addView(top);

            LinearLayout track = new LinearLayout(this);
            track.setBackground(AppTheme.roundRect(this, theme.border, 4));
            LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(-1, dp(5));
            trLp.topMargin = dp(7);
            float clamped = Math.max(1f, Math.min(100f, pct));
            View fill = new View(this);
            fill.setBackground(AppTheme.roundRect(this, pct > 85 ? theme.danger : theme.accent, 4));
            track.addView(fill, new LinearLayout.LayoutParams(0, -1, clamped));
            if (clamped < 100f) {
                track.addView(new View(this), new LinearLayout.LayoutParams(0, -1, 100f - clamped));
            }
            storageBanner.addView(track, trLp);
        } catch (Exception ignored) {
            storageBanner.setVisibility(View.GONE);
        }
    }

    private void renderBreadcrumbs() {
        if (breadcrumbRow == null || currentDir == null || rootDir == null) return;
        breadcrumbRow.removeAllViews();

        List<File> chain = new ArrayList<>();
        File cursor = currentDir;
        String rootPath = rootDir.getAbsolutePath();
        while (cursor != null) {
            chain.add(cursor);
            if (cursor.getAbsolutePath().equals(rootPath)) break;
            File parent = cursor.getParentFile();
            if (parent == null || parent.equals(cursor)) break;
            cursor = parent;
        }
        Collections.reverse(chain);

        for (int i = 0; i < chain.size(); i++) {
            final File target = chain.get(i);
            boolean isLast = i == chain.size() - 1;
            String label = target.getAbsolutePath().equals(rootPath) ? "Internal" : target.getName();

            TextView seg = new TextView(this);
            seg.setText(label);
            seg.setTextSize(13);
            seg.setTypeface(Typeface.DEFAULT, isLast ? Typeface.BOLD : Typeface.NORMAL);
            seg.setTextColor(isLast ? theme.accent : theme.muted);
            seg.setBackground(theme.rippleCard(this, isLast ? theme.accentSoft : Color.TRANSPARENT, 8));
            seg.setPadding(dp(8), dp(5), dp(8), dp(5));
            if (!isLast) {
                seg.setOnClickListener(v -> {
                    exitSelectionMode();
                    activeCategory = FileItem.CAT_ALL;
                    renderCategories();
                    loadDirectory(target);
                });
            }
            breadcrumbRow.addView(seg);

            if (!isLast) {
                TextView sep = makeText("›", 14, false, theme.muted);
                sep.setPadding(dp(2), 0, dp(2), 0);
                breadcrumbRow.addView(sep);
            }
        }
        breadcrumbScroll.post(() -> breadcrumbScroll.fullScroll(View.FOCUS_RIGHT));
    }

    private void renderCategories() {
        if (categoryRow == null) return;
        categoryRow.removeAllViews();
        for (String cat : CATEGORIES) {
            boolean active = cat.equals(activeCategory);
            TextView chip = pillBtn(cat, active ? theme.accent : theme.surface, active ? Color.WHITE : theme.muted, () -> {
                activeCategory = cat;
                renderCategories();
                applyFilterAndSort();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = dp(6);
            categoryRow.addView(chip, lp);
        }
    }

    private void loadDirectory(File dir) {
        if (dir == null) return;
        currentDir = dir;
        renderBreadcrumbs();
        storageBanner.setVisibility(dir.equals(rootDir) ? View.VISIBLE : View.GONE);
        if (dir.equals(rootDir)) refreshStorageBanner();

        io.execute(() -> {
            List<FileItem> loaded = new ArrayList<>();
            File[] files = dir.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (TrashManager.TRASH_DIR_NAME.equals(f.getName())) continue;
                    if (!showHidden && f.getName().startsWith(".")) continue;
                    loaded.add(new FileItem(f));
                }
            }
            main.post(() -> {
                allItems.clear();
                allItems.addAll(loaded);
                applyFilterAndSort();
                updateTrashBadge();
            });
        });
    }

    private void applyFilterAndSort() {
        String q = searchInput != null ? searchInput.getText().toString().trim().toLowerCase(Locale.ROOT) : "";
        visibleItems.clear();
        for (FileItem item : allItems) {
            if (!q.isEmpty() && !item.name.toLowerCase(Locale.ROOT).contains(q)) continue;
            if (!FileItem.CAT_ALL.equals(activeCategory)) {
                if (item.directory || !activeCategory.equals(item.category)) continue;
            }
            visibleItems.add(item);
        }

        Collections.sort(visibleItems, (a, b) -> {
            if (a.directory != b.directory) return a.directory ? -1 : 1;
            int cmp;
            switch (sortField) {
                case SORT_DATE:
                    cmp = Long.compare(a.lastModified, b.lastModified);
                    break;
                case SORT_SIZE:
                    cmp = Long.compare(a.size, b.size);
                    break;
                case SORT_TYPE:
                    cmp = a.extension.compareToIgnoreCase(b.extension);
                    if (cmp == 0) cmp = a.name.compareToIgnoreCase(b.name);
                    break;
                case SORT_NAME:
                default:
                    cmp = a.name.compareToIgnoreCase(b.name);
                    break;
            }
            return sortAsc ? cmp : -cmp;
        });

        int dirs = 0, files = 0;
        for (FileItem item : visibleItems) {
            if (item.directory) dirs++;
            else files++;
        }
        metaCountTv.setText(dirs + " folders • " + files + " files");
        emptyTv.setVisibility(visibleItems.isEmpty() ? View.VISIBLE : View.GONE);
        fileGrid.setVisibility(visibleItems.isEmpty() ? View.GONE : View.VISIBLE);
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    private void onItemClick(FileItem item) {
        if (selectionMode) {
            toggleSelection(item);
            return;
        }
        if (item.directory) {
            if (searchInput != null) searchInput.setText("");
            activeCategory = FileItem.CAT_ALL;
            renderCategories();
            loadDirectory(item.file);
        } else if (item.isImage()) {
            FileDialogs.showImagePreview(this, item, theme, this);
        } else if (item.isTextPreviewable() && item.size <= 2 * 1024 * 1024) {
            FileDialogs.showTextPreview(this, item, theme, this);
        } else if (item.isZip()) {
            showZipOptions(item);
        } else {
            onOpenExternal(item);
        }
    }

    private void onItemLongClick(FileItem item) {
        if (!selectionMode) {
            selectionMode = true;
            selectedPaths.clear();
        }
        toggleSelection(item);
    }

    private void toggleSelection(FileItem item) {
        if (selectedPaths.contains(item.path)) selectedPaths.remove(item.path);
        else selectedPaths.add(item.path);
        if (selectedPaths.isEmpty()) {
            exitSelectionMode();
        } else {
            updateSelectionUi();
        }
    }

    private void toggleSelectAll() {
        if (selectedPaths.size() == visibleItems.size()) {
            selectedPaths.clear();
            exitSelectionMode();
        } else {
            selectedPaths.clear();
            for (FileItem item : visibleItems) selectedPaths.add(item.path);
            updateSelectionUi();
        }
    }

    private void exitSelectionMode() {
        selectionMode = false;
        selectedPaths.clear();
        updateSelectionUi();
    }

    private void updateSelectionUi() {
        if (normalHeader == null) return;
        normalHeader.setVisibility(selectionMode ? View.GONE : View.VISIBLE);
        selectionHeader.setVisibility(selectionMode ? View.VISIBLE : View.GONE);
        selectionCountTv.setText(selectedPaths.size() + " selected");
        updateBottomBars();
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    private void updateBottomBars() {
        if (selectionBar == null || pasteBar == null) return;
        selectionBar.setVisibility(selectionMode ? View.VISIBLE : View.GONE);
        if (!selectionMode && !clipboard.isEmpty()) {
            pasteBar.setVisibility(View.VISIBLE);
            pasteInfoTv.setText(clipboard.size() + " item" + (clipboard.size() == 1 ? "" : "s")
                    + " ready to " + (clipboardMove ? "Move" : "Copy"));
        } else {
            pasteBar.setVisibility(View.GONE);
        }
    }

    private void updateTrashBadge() {
        if (trashBtn == null) return;
        int n = trashManager.count();
        trashBtn.setText(n > 0 ? "Bin (" + n + ")" : "Bin");
    }

    private List<File> selectedItems() {
        List<File> out = new ArrayList<>();
        for (FileItem item : allItems) {
            if (selectedPaths.contains(item.path)) out.add(item.file);
        }
        return out;
    }

    private void stageClipboard(List<File> files, boolean move) {
        if (files.isEmpty()) return;
        clipboard.clear();
        clipboard.addAll(files);
        clipboardMove = move;
        exitSelectionMode();
        updateBottomBars();
        toast((move ? "Move: " : "Copy: ") + files.size() + " selected. Navigate to destination & tap Paste.");
    }

    private void executePaste() {
        if (clipboard.isEmpty()) return;
        List<File> sources = new ArrayList<>(clipboard);
        boolean move = clipboardMove;
        File dest = currentDir;
        clipboard.clear();
        updateBottomBars();

        runWithProgress(move ? "Moving files..." : "Copying files...", progress -> {
            int ok = 0;
            for (File src : sources) {
                if (progress.isCancelled()) break;
                if (move) FileOps.move(src, dest, progress);
                else FileOps.copy(src, dest, progress);
                ok++;
            }
            return ok + " item" + (ok == 1 ? "" : "s") + (move ? " moved" : " copied");
        });
    }

    private void showItemMenu(FileItem item) {
        List<String> opts = new ArrayList<>();
        opts.add("Open");
        if (item.isImage() || item.isTextPreviewable()) opts.add("Preview");
        if (item.isZip()) opts.add("Extract ZIP");
        opts.add("Compress to ZIP");
        opts.add("Copy");
        opts.add("Move");
        opts.add("Rename");
        if (!item.directory) opts.add("Share");
        opts.add("Details");
        opts.add("Move to Recycle Bin");

        new AlertDialog.Builder(this, theme.dialogThemeRes())
                .setTitle(item.name)
                .setItems(opts.toArray(new String[0]), (d, which) -> {
                    String action = opts.get(which);
                    switch (action) {
                        case "Open":
                            onItemClick(item);
                            break;
                        case "Preview":
                            if (item.isImage()) FileDialogs.showImagePreview(this, item, theme, this);
                            else FileDialogs.showTextPreview(this, item, theme, this);
                            break;
                        case "Extract ZIP":
                            showZipOptions(item);
                            break;
                        case "Compress to ZIP":
                            showCompressDialog(Collections.singletonList(item.file));
                            break;
                        case "Copy":
                            stageClipboard(Collections.singletonList(item.file), false);
                            break;
                        case "Move":
                            stageClipboard(Collections.singletonList(item.file), true);
                            break;
                        case "Rename":
                            showRenameDialog(item);
                            break;
                        case "Share":
                            onShare(item);
                            break;
                        case "Details":
                            FileDialogs.showDetails(this, item, theme);
                            break;
                        case "Move to Recycle Bin":
                            confirmDelete(Collections.singletonList(item.file));
                            break;
                    }
                })
                .show();
    }

    private void showZipOptions(FileItem zipItem) {
        String[] choices = {"Extract to subfolder", "Extract here", "Open externally", "Details"};
        new AlertDialog.Builder(this, theme.dialogThemeRes())
                .setTitle(zipItem.name)
                .setItems(choices, (d, which) -> {
                    if (which == 0) {
                        String folderName = zipItem.name.replaceAll("(?i)\\.zip$", "");
                        File targetDir = FileOps.uniqueTarget(currentDir, folderName);
                        runWithProgress("Extracting ZIP...", p -> {
                            ZipUtil.extract(zipItem.file, targetDir, p);
                            return "Extracted to " + targetDir.getName();
                        });
                    } else if (which == 1) {
                        runWithProgress("Extracting ZIP...", p -> {
                            ZipUtil.extract(zipItem.file, currentDir, p);
                            return "Extracted here";
                        });
                    } else if (which == 2) {
                        onOpenExternal(zipItem);
                    } else {
                        FileDialogs.showDetails(this, zipItem, theme);
                    }
                })
                .show();
    }

    private void showCompressDialog(List<File> sources) {
        if (sources.isEmpty()) return;
        String defaultName = sources.size() == 1 ? sources.get(0).getName() + ".zip" : "Archive.zip";
        askText("Compress to ZIP", defaultName, name -> {
            if (!name.toLowerCase(Locale.ROOT).endsWith(".zip")) name += ".zip";
            if (!FileOps.isValidName(name)) {
                toast("Invalid archive name");
                return;
            }
            File outputZip = FileOps.uniqueTarget(currentDir, name);
            exitSelectionMode();
            runWithProgress("Compressing ZIP...", p -> {
                ZipUtil.compress(sources, outputZip, p);
                return "Created " + outputZip.getName();
            });
        });
    }

    private void confirmDelete(List<File> files) {
        if (files.isEmpty()) return;
        String msg = files.size() == 1
                ? "Move \"" + files.get(0).getName() + "\" to Recycle Bin?"
                : "Move " + files.size() + " selected items to Recycle Bin?";

        new AlertDialog.Builder(this, theme.dialogThemeRes())
                .setTitle("Delete")
                .setMessage(msg + "\nYou can restore items anytime from Recycle Bin.")
                .setNegativeButton("Cancel", null)
                .setNeutralButton("Delete Forever", (d, w) -> {
                    exitSelectionMode();
                    runWithProgress("Deleting permanently...", p -> {
                        int ok = 0;
                        for (File f : files) {
                            if (p.isCancelled()) break;
                            p.onUpdate(f.getName());
                            if (FileOps.deleteRecursive(f)) ok++;
                        }
                        return "Permanently deleted " + ok + " item" + (ok == 1 ? "" : "s");
                    });
                })
                .setPositiveButton("Move to Bin", (d, w) -> {
                    exitSelectionMode();
                    runWithProgress("Moving to Recycle Bin...", p -> {
                        int ok = 0;
                        for (File f : files) {
                            if (p.isCancelled()) break;
                            p.onUpdate(f.getName());
                            trashManager.moveToTrash(f);
                            ok++;
                        }
                        return "Moved " + ok + " item" + (ok == 1 ? "" : "s") + " to Recycle Bin";
                    });
                })
                .show();
    }

    private void showCreateFolderDialog() {
        askText("New Folder", "New Folder", name -> {
            if (!FileOps.isValidName(name)) {
                toast("Invalid folder name");
                return;
            }
            File dir = new File(currentDir, name);
            if (dir.exists()) {
                toast("Folder already exists");
                return;
            }
            if (dir.mkdirs()) {
                loadDirectory(currentDir);
            } else {
                toast("Could not create folder");
            }
        });
    }

    private void showCreateFileDialog() {
        askText("New File", "note.txt", name -> {
            if (!FileOps.isValidName(name)) {
                toast("Invalid file name");
                return;
            }
            File f = new File(currentDir, name);
            if (f.exists()) {
                toast("File already exists");
                return;
            }
            try {
                if (f.createNewFile()) {
                    loadDirectory(currentDir);
                } else {
                    toast("Could not create file");
                }
            } catch (IOException e) {
                toast("Error: " + e.getMessage());
            }
        });
    }

    private void showRenameDialog(FileItem item) {
        askText("Rename", item.name, name -> {
            if (!FileOps.isValidName(name)) {
                toast("Invalid name");
                return;
            }
            File target = new File(item.file.getParentFile(), name);
            if (target.exists()) {
                toast("An item with that name already exists");
                return;
            }
            if (item.file.renameTo(target)) {
                loadDirectory(currentDir);
            } else {
                toast("Rename failed");
            }
        });
    }

    private void showSortDialog() {
        String[] labels = {
                "Name (A → Z)", "Name (Z → A)",
                "Date (Newest)", "Date (Oldest)",
                "Size (Largest)", "Size (Smallest)",
                "Type (A → Z)"
        };
        int current = sortField == SORT_NAME ? (sortAsc ? 0 : 1)
                : sortField == SORT_DATE ? (sortAsc ? 3 : 2)
                : sortField == SORT_SIZE ? (sortAsc ? 5 : 4)
                : 6;

        new AlertDialog.Builder(this, theme.dialogThemeRes())
                .setTitle("Sort by")
                .setSingleChoiceItems(labels, current, (d, which) -> {
                    switch (which) {
                        case 0: sortField = SORT_NAME; sortAsc = true; break;
                        case 1: sortField = SORT_NAME; sortAsc = false; break;
                        case 2: sortField = SORT_DATE; sortAsc = false; break;
                        case 3: sortField = SORT_DATE; sortAsc = true; break;
                        case 4: sortField = SORT_SIZE; sortAsc = false; break;
                        case 5: sortField = SORT_SIZE; sortAsc = true; break;
                        case 6: sortField = SORT_TYPE; sortAsc = true; break;
                    }
                    prefs.edit().putInt(KEY_SORT_FIELD, sortField).putBoolean(KEY_SORT_ASC, sortAsc).apply();
                    sortBtn.setText(sortLabel());
                    applyFilterAndSort();
                    d.dismiss();
                })
                .show();
    }

    private String sortLabel() {
        String arrow = sortAsc ? "↑" : "↓";
        switch (sortField) {
            case SORT_DATE: return "Date " + arrow;
            case SORT_SIZE: return "Size " + arrow;
            case SORT_TYPE: return "Type " + arrow;
            case SORT_NAME:
            default: return "Name " + arrow;
        }
    }

    private void showOverflowMenu() {
        String[] items = {
                "Storage Analyzer",
                "Recycle Bin (" + trashManager.count() + ")",
                "New Folder",
                "New File",
                (showHidden ? "Hide" : "Show") + " Hidden Files",
                "Refresh"
        };
        new AlertDialog.Builder(this, theme.dialogThemeRes())
                .setTitle("SwiftFiles")
                .setItems(items, (d, which) -> {
                    switch (which) {
                        case 0: FileDialogs.showStorageAnalyzer(this, rootDir, theme, this); break;
                        case 1: FileDialogs.showTrashDialog(this, trashManager, theme, this); break;
                        case 2: showCreateFolderDialog(); break;
                        case 3: showCreateFileDialog(); break;
                        case 4:
                            showHidden = !showHidden;
                            prefs.edit().putBoolean(KEY_HIDDEN, showHidden).apply();
                            loadDirectory(currentDir);
                            break;
                        case 5: loadDirectory(currentDir); break;
                    }
                })
                .show();
    }

    private void toggleSearch() {
        searchVisible = !searchVisible;
        searchContainer.setVisibility(searchVisible ? View.VISIBLE : View.GONE);
        if (!searchVisible) {
            searchInput.setText("");
        } else {
            searchInput.requestFocus();
        }
    }

    private void toggleGridMode() {
        gridMode = !gridMode;
        prefs.edit().putBoolean(KEY_GRID, gridMode).apply();
        buildUi();
        applyFilterAndSort();
    }

    private void toggleTheme() {
        darkMode = !darkMode;
        prefs.edit().putBoolean(KEY_DARK, darkMode).apply();
        buildUi();
        applyFilterAndSort();
    }

    private interface TaskWork {
        String run(FileOps.Progress progress) throws Exception;
    }

    private void runWithProgress(String title, TaskWork work) {
        AtomicBoolean cancelled = new AtomicBoolean(false);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        box.setPadding(pad, dp(16), pad, dp(16));

        ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setIndeterminate(true);
        box.addView(pb, new LinearLayout.LayoutParams(-1, -2));

        TextView statusTv = makeText("Working...", 12, false, theme.muted);
        statusTv.setSingleLine(true);
        statusTv.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(-1, -2);
        sLp.topMargin = dp(8);
        box.addView(statusTv, sLp);

        AlertDialog dialog = new AlertDialog.Builder(this, theme.dialogThemeRes())
                .setTitle(title)
                .setView(box)
                .setCancelable(false)
                .setNegativeButton("Cancel", (d, w) -> cancelled.set(true))
                .show();

        FileOps.Progress progress = new FileOps.Progress() {
            @Override
            public void onUpdate(String itemName) {
                main.post(() -> statusTv.setText(itemName));
            }

            @Override
            public boolean isCancelled() {
                return cancelled.get();
            }
        };

        io.execute(() -> {
            String message;
            try {
                message = work.run(progress);
            } catch (Exception e) {
                message = "Error: " + (e.getMessage() != null ? e.getMessage() : "Operation failed");
            }
            final String finalMsg = message;
            main.post(() -> {
                if (dialog.isShowing()) dialog.dismiss();
                toast(finalMsg);
                loadDirectory(currentDir);
            });
        });
    }

    private interface TextCallback {
        void onSubmit(String value);
    }

    private void askText(String title, String initial, TextCallback cb) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setText(initial);
        input.setTextColor(theme.text);
        int dot = initial.lastIndexOf('.');
        input.setSelection(0, dot > 0 ? dot : initial.length());

        LinearLayout wrap = new LinearLayout(this);
        int pad = dp(20);
        wrap.setPadding(pad, dp(8), pad, 0);
        wrap.addView(input, new LinearLayout.LayoutParams(-1, -2));

        new AlertDialog.Builder(this, theme.dialogThemeRes())
                .setTitle(title)
                .setView(wrap)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("OK", (d, w) -> cb.onSubmit(input.getText().toString().trim()))
                .show();
    }

    @Override
    public void onOpenExternal(FileItem item) {
        try {
            Uri uri = AppFileProvider.uriForFile(item.file);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, item.mime);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, "Open with"));
        } catch (Exception e) {
            toast("No app found to open this file");
        }
    }

    @Override
    public void onShare(FileItem item) {
        if (item.directory) {
            toast("Compress folder to ZIP first to share");
            return;
        }
        try {
            Uri uri = AppFileProvider.uriForFile(item.file);
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType(item.mime);
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, "Share"));
        } catch (Exception e) {
            toast("Share failed");
        }
    }

    private void shareMultiple(List<File> files) {
        ArrayList<Uri> uris = new ArrayList<>();
        for (File f : files) {
            if (f.isFile()) uris.add(AppFileProvider.uriForFile(f));
        }
        if (uris.isEmpty()) {
            toast("Select at least one file to share");
            return;
        }
        try {
            Intent i = new Intent(Intent.ACTION_SEND_MULTIPLE);
            i.setType("*/*");
            i.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, "Share " + uris.size() + " files"));
            exitSelectionMode();
        } catch (Exception e) {
            toast("Share failed");
        }
    }

    @Override
    public void onNavigateTo(File dir) {
        if (dir != null && dir.isDirectory()) {
            exitSelectionMode();
            activeCategory = FileItem.CAT_ALL;
            renderCategories();
            loadDirectory(dir);
        }
    }

    @Override
    public void onTrashChanged() {
        updateTrashBadge();
        loadDirectory(currentDir);
    }

    @Override
    public void onBackPressed() {
        if (selectionMode) {
            exitSelectionMode();
        } else if (searchVisible) {
            toggleSearch();
        } else if (currentDir != null && rootDir != null && !currentDir.getAbsolutePath().equals(rootDir.getAbsolutePath())) {
            File parent = currentDir.getParentFile();
            if (parent != null) loadDirectory(parent);
            else super.onBackPressed();
        } else {
            super.onBackPressed();
        }
    }

    // --- UI helper builders ---
    private int dp(float v) {
        return AppTheme.dp(this, v);
    }

    private TextView makeText(String s, float sizeSp, boolean bold, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private TextView iconBtn(String label, String contentDesc, Runnable onClick) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(17);
        t.setTextColor(theme.text);
        t.setGravity(Gravity.CENTER);
        t.setContentDescription(contentDesc);
        t.setBackground(theme.rippleCard(this, Color.TRANSPARENT, 10));
        t.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        t.setOnClickListener(v -> onClick.run());
        return t;
    }

    private TextView pillBtn(String label, int bg, int fg, Runnable onClick) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(12);
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setTextColor(fg);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(11), dp(6), dp(11), dp(6));
        t.setBackground(theme.rippleCard(this, bg, 10));
        t.setOnClickListener(v -> onClick.run());
        return t;
    }

    private TextView batchActionBtn(String label, int color, Runnable onClick) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(13);
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(6), dp(10), dp(6), dp(10));
        t.setBackground(theme.rippleCard(this, Color.TRANSPARENT, 10));
        t.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        t.setOnClickListener(v -> onClick.run());
        return t;
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    // --- Fast recycled Adapter supporting BOTH List and Grid layouts ---
    private class FileAdapter extends BaseAdapter {
        @Override public int getCount() { return visibleItems.size(); }
        @Override public Object getItem(int position) { return visibleItems.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            FileItem item = visibleItems.get(position);
            boolean selected = selectedPaths.contains(item.path);
            return gridMode ? bindGrid(item, selected, convertView) : bindList(item, selected, convertView);
        }

        private View bindList(FileItem item, boolean selected, View convertView) {
            ListHolder h;
            if (convertView == null || !(convertView.getTag() instanceof ListHolder)) {
                LinearLayout row = new LinearLayout(MainActivity.this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(10), dp(9), dp(6), dp(9));

                // Icon / Thumbnail box
                android.widget.FrameLayout iconBox = new android.widget.FrameLayout(MainActivity.this);
                TextView badge = new TextView(MainActivity.this);
                badge.setTextSize(10);
                badge.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                badge.setGravity(Gravity.CENTER);
                iconBox.addView(badge, new android.widget.FrameLayout.LayoutParams(-1, -1));

                ImageView thumb = new ImageView(MainActivity.this);
                thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iconBox.addView(thumb, new android.widget.FrameLayout.LayoutParams(-1, -1));
                row.addView(iconBox, new LinearLayout.LayoutParams(dp(42), dp(42)));

                LinearLayout info = new LinearLayout(MainActivity.this);
                info.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(0, -2, 1);
                infoLp.leftMargin = dp(12);
                TextView name = makeText("", 14, true, theme.text);
                name.setSingleLine(true);
                name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                TextView sub = makeText("", 12, false, theme.muted);
                sub.setSingleLine(true);
                info.addView(name);
                info.addView(sub);
                row.addView(info, infoLp);

                TextView more = new TextView(MainActivity.this);
                more.setText("⋮");
                more.setTextSize(18);
                more.setGravity(Gravity.CENTER);
                more.setTextColor(theme.muted);
                more.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(36)));
                row.addView(more);

                h = new ListHolder(row, iconBox, badge, thumb, name, sub, more);
                row.setTag(h);
                convertView = row;
            } else {
                h = (ListHolder) convertView.getTag();
            }

            h.root.setBackground(theme.rippleCard(MainActivity.this, selected ? theme.selectedBg : Color.TRANSPARENT, 12));
            h.name.setText(item.name);
            h.name.setTextColor(theme.text);
            h.sub.setText(item.directory
                    ? item.childCount + " item" + (item.childCount == 1 ? "" : "s") + "  •  " + FileItem.formatShortDate(item.lastModified)
                    : FileItem.formatSize(item.size) + "  •  " + FileItem.formatShortDate(item.lastModified));
            h.sub.setTextColor(theme.muted);

            int catColor = theme.categoryColor(item.category, item.directory);
            h.iconBox.setBackground(AppTheme.roundRect(MainActivity.this, selected ? theme.accent : theme.categoryBg(item.category, item.directory), 10));
            if (selected) {
                h.badge.setText("✓");
                h.badge.setTextColor(Color.WHITE);
                h.badge.setTextSize(16);
                h.thumb.setVisibility(View.GONE);
            } else if (item.isImage() || item.isVideo()) {
                h.badge.setText(item.badge());
                h.badge.setTextColor(catColor);
                h.badge.setTextSize(10);
                h.thumb.setVisibility(View.VISIBLE);
                thumbLoader.load(item, h.thumb);
            } else {
                h.badge.setText(item.badge());
                h.badge.setTextColor(catColor);
                h.badge.setTextSize(10);
                h.thumb.setTag(null);
                h.thumb.setImageDrawable(null);
                h.thumb.setVisibility(View.GONE);
            }

            h.more.setVisibility(selectionMode ? View.INVISIBLE : View.VISIBLE);
            h.more.setOnClickListener(v -> showItemMenu(item));
            return convertView;
        }

        private View bindGrid(FileItem item, boolean selected, View convertView) {
            GridHolder h;
            if (convertView == null || !(convertView.getTag() instanceof GridHolder)) {
                LinearLayout card = new LinearLayout(MainActivity.this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setGravity(Gravity.CENTER_HORIZONTAL);
                card.setPadding(dp(8), dp(10), dp(8), dp(8));

                android.widget.FrameLayout iconBox = new android.widget.FrameLayout(MainActivity.this);
                TextView badge = new TextView(MainActivity.this);
                badge.setTextSize(13);
                badge.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                badge.setGravity(Gravity.CENTER);
                iconBox.addView(badge, new android.widget.FrameLayout.LayoutParams(-1, -1));

                ImageView thumb = new ImageView(MainActivity.this);
                thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iconBox.addView(thumb, new android.widget.FrameLayout.LayoutParams(-1, -1));
                card.addView(iconBox, new LinearLayout.LayoutParams(-1, dp(64)));

                TextView name = makeText("", 12, true, theme.text);
                name.setGravity(Gravity.CENTER);
                name.setMaxLines(2);
                name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(-1, dp(34));
                nLp.topMargin = dp(6);
                card.addView(name, nLp);

                TextView sub = makeText("", 10, false, theme.muted);
                sub.setGravity(Gravity.CENTER);
                sub.setSingleLine(true);
                card.addView(sub);

                h = new GridHolder(card, iconBox, badge, thumb, name, sub);
                card.setTag(h);
                convertView = card;
            } else {
                h = (GridHolder) convertView.getTag();
            }

            h.root.setBackground(theme.rippleCardBorder(
                    MainActivity.this,
                    selected ? theme.selectedBg : theme.surface,
                    selected ? theme.accent : theme.border,
                    12));
            h.name.setText(item.name);
            h.name.setTextColor(theme.text);
            h.sub.setText(item.directory ? item.childCount + " items" : FileItem.formatSize(item.size));
            h.sub.setTextColor(theme.muted);

            int catColor = theme.categoryColor(item.category, item.directory);
            h.iconBox.setBackground(AppTheme.roundRect(MainActivity.this, selected ? theme.accent : theme.categoryBg(item.category, item.directory), 9));
            if (selected) {
                h.badge.setText("✓");
                h.badge.setTextColor(Color.WHITE);
                h.badge.setTextSize(20);
                h.thumb.setVisibility(View.GONE);
            } else if (item.isImage() || item.isVideo()) {
                h.badge.setText(item.badge());
                h.badge.setTextColor(catColor);
                h.badge.setTextSize(12);
                h.thumb.setVisibility(View.VISIBLE);
                thumbLoader.load(item, h.thumb);
            } else {
                h.badge.setText(item.badge());
                h.badge.setTextColor(catColor);
                h.badge.setTextSize(13);
                h.thumb.setTag(null);
                h.thumb.setImageDrawable(null);
                h.thumb.setVisibility(View.GONE);
            }
            return convertView;
        }
    }

    private static class ListHolder {
        final LinearLayout root;
        final android.widget.FrameLayout iconBox;
        final TextView badge, name, sub, more;
        final ImageView thumb;

        ListHolder(LinearLayout root, android.widget.FrameLayout iconBox, TextView badge,
                   ImageView thumb, TextView name, TextView sub, TextView more) {
            this.root = root;
            this.iconBox = iconBox;
            this.badge = badge;
            this.thumb = thumb;
            this.name = name;
            this.sub = sub;
            this.more = more;
        }
    }

    private static class GridHolder {
        final LinearLayout root;
        final android.widget.FrameLayout iconBox;
        final TextView badge, name, sub;
        final ImageView thumb;

        GridHolder(LinearLayout root, android.widget.FrameLayout iconBox, TextView badge,
                   ImageView thumb, TextView name, TextView sub) {
            this.root = root;
            this.iconBox = iconBox;
            this.badge = badge;
            this.thumb = thumb;
            this.name = name;
            this.sub = sub;
        }
    }
}

package com.glitched.statussaver;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.LruCache;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowInsets;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.MediaController;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.VideoView;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final int BG_TOP        = 0xFF0B201A;
    private static final int BG_BOTTOM     = 0xFF070F0D;
    private static final int CARD          = 0xFF10201C;
    private static final int CARD_STROKE   = 0xFF1D332C;
    private static final int TEXT          = 0xFFF1FFFA;
    private static final int MUTED         = 0xFF86A79D;
    private static final int ACCENT        = 0xFF19C6A3;
    private static final int ACCENT_DEEP   = 0xFF0C9A80;
    private static final int INK           = 0xFF04211A;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService pool = Executors.newFixedThreadPool(3);
    private final List<File> allFiles = new ArrayList<>();
    private final List<File> shownFiles = new ArrayList<>();
    private final LinkedHashSet<String> selected = new LinkedHashSet<>();
    private final LruCache<String, Bitmap> thumbs = new LruCache<String, Bitmap>(48 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) {
            return value.getByteCount();
        }
    };

    private FrameLayout root;
    private LinearLayout header;
    private FrameLayout tabBar;
    private View pill;
    private TextView tabImg;
    private TextView tabVid;
    private TextView countView;
    private TextView emptyTitle;
    private TextView emptySub;
    private LinearLayout emptyView;
    private ScrollView scroll;
    private LinearLayout gridWrap;
    private LinearLayout bottomBar;
    private FrameLayout reloadBtn;
    private ImageView reloadIcon;
    private FrameLayout saveBtn;
    private ImageView saveIcon;
    private TextView saveLabel;
    private FrameLayout permOverlay;
    private TextView snackView;

    private FrameLayout viewer;
    private FrameLayout viewerStage;
    private ImageView viewerImage;
    private VideoView viewerVideo;
    private TextView viewerTitle;
    private TextView viewerSelectLabel;
    private int viewerIndex = -1;
    private boolean viewerSaving = false;
    private float viewerDownX = 0f;
    private float viewerDownY = 0f;

    private boolean videoTab = false;
    private boolean access = false;
    private boolean scanning = false;
    private boolean saving = false;
    private int pillWidth = 0;

    private final List<Holder> holders = new ArrayList<>();

    static class Holder {
        File file;
        FrameLayout card;
        ImageView image;
        FrameLayout checkWrap;
        ImageView check;
        GradientDrawable bg;
        boolean selected;
        String tag;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Window w = getWindow();
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(BG_BOTTOM);
        w.getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);

        buildUi();
        access = hasAccess();
        if (access) {
            scan(false);
        } else {
            showPermission(true);
        }
        playIntro();
    }

    // ------------------------------------------------------------------ UI

    private void buildUi() {
        root = new FrameLayout(this);
        root.setBackground(gradient(new int[]{BG_TOP, BG_BOTTOM}, GradientDrawable.Orientation.TOP_BOTTOM, 0));
        setContentView(root);

        addOrbs();

        LinearLayout main = new LinearLayout(this);
        main.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams mainLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        root.addView(main, mainLp);

        buildHeader(main);
        buildTabs(main);
        buildContent(main);
        buildBottomBar();
        buildPermission();

        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = insets.getSystemWindowInsetTop();
            int bottom = insets.getSystemWindowInsetBottom();
            main.setPadding(0, top, 0, 0);
            bottomBar.setPadding(D(16), D(10), D(16), D(12) + bottom);
            return insets;
        });
        root.requestApplyInsets();
    }

    private void addOrbs() {
        View orb1 = new View(this);
        GradientDrawable g1 = new GradientDrawable();
        g1.setShape(GradientDrawable.OVAL);
        g1.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        g1.setGradientRadius(D(150));
        g1.setColors(new int[]{0x5519C6A3, 0x0019C6A3});
        orb1.setBackground(g1);
        FrameLayout.LayoutParams lp1 = new FrameLayout.LayoutParams(D(320), D(320));
        lp1.gravity = Gravity.TOP | Gravity.END;
        lp1.topMargin = -D(90);
        lp1.rightMargin = -D(110);
        root.addView(orb1, lp1);

        View orb2 = new View(this);
        GradientDrawable g2 = new GradientDrawable();
        g2.setShape(GradientDrawable.OVAL);
        g2.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        g2.setGradientRadius(D(110));
        g2.setColors(new int[]{0x3300E5B8, 0x0000E5B8});
        orb2.setBackground(g2);
        FrameLayout.LayoutParams lp2 = new FrameLayout.LayoutParams(D(230), D(230));
        lp2.gravity = Gravity.TOP | Gravity.START;
        lp2.topMargin = D(70);
        lp2.leftMargin = -D(120);
        root.addView(orb2, lp2);

        breathe(orb1, 1.14f, 42f, 9000);
        breathe(orb2, 0.86f, 26f, 12000);
    }

    private void breathe(View v, float scale, float drift, long duration) {
        android.animation.ValueAnimator va = android.animation.ValueAnimator.ofFloat(0f, 1f);
        va.setDuration(duration);
        va.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        va.setRepeatMode(android.animation.ValueAnimator.REVERSE);
        va.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
        va.addUpdateListener(a -> {
            float f = (float) a.getAnimatedValue();
            v.setScaleX(1f + (scale - 1f) * f);
            v.setScaleY(1f + (scale - 1f) * f);
            v.setTranslationY(drift * f);
        });
        va.start();
    }

    private void buildHeader(LinearLayout parent) {
        header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(D(24), D(30), D(24), D(20));

        TextView mark = textLabel("WSS", 44, TEXT, Typeface.BOLD);
        mark.setLetterSpacing(0.10f);
        header.addView(mark);

        TextView by = textLabel("by gl1tched", 16, ACCENT, Typeface.ITALIC);
        by.setLetterSpacing(0.02f);
        LinearLayout.LayoutParams byLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        byLp.topMargin = D(2);
        header.addView(by, byLp);

        TextView tagline = textLabel("Every status, saved beautifully.", 13, MUTED, Typeface.NORMAL);
        LinearLayout.LayoutParams tagLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tagLp.topMargin = D(12);
        header.addView(tagline, tagLp);

        parent.addView(header);
    }

    private void buildTabs(LinearLayout parent) {
        tabBar = new FrameLayout(this);
        tabBar.setBackground(rounded(0xFF11211D, D(30)));
        tabBar.setElevation(D(1));
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, D(56));
        barLp.setMargins(D(20), D(4), D(20), 0);
        parent.addView(tabBar, barLp);

        pill = new View(this);
        GradientDrawable pillBg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT, new int[]{ACCENT_DEEP, ACCENT});
        pillBg.setCornerRadius(D(26));
        pill.setBackground(pillBg);
        pill.setElevation(0);
        FrameLayout.LayoutParams pillLp = new FrameLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT);
        pillLp.setMargins(D(5), D(5), D(5), D(5));
        tabBar.addView(pill, pillLp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setElevation(D(4));
        tabBar.addView(row, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        tabImg = tabLabel("Images");
        tabVid = tabLabel("Videos");
        row.addView(tabImg, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        row.addView(tabVid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        tabImg.setOnClickListener(v -> switchMode(false));
        tabVid.setOnClickListener(v -> switchMode(true));

        tabBar.post(() -> {
            pillWidth = (tabBar.getWidth() - D(10)) / 2;
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) pill.getLayoutParams();
            lp.width = pillWidth;
            pill.setLayoutParams(lp);
            pill.setTranslationX(videoTab ? pillWidth : 0f);
            updateTabColors(false);
        });
    }

    private TextView tabLabel(String s) {
        TextView t = textLabel(s, 14, MUTED, Typeface.BOLD);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private void buildContent(LinearLayout parent) {
        countView = textLabel("Scanning statuses…", 13, MUTED, Typeface.NORMAL);
        countView.setPadding(D(24), D(14), D(24), D(8));
        parent.addView(countView);

        FrameLayout area = new FrameLayout(this);
        LinearLayout.LayoutParams areaLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        parent.addView(area, areaLp);

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        area.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        gridWrap = new LinearLayout(this);
        gridWrap.setOrientation(LinearLayout.VERTICAL);
        gridWrap.setPadding(D(14), D(4), D(14), D(140));
        scroll.addView(gridWrap, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        emptyView = new LinearLayout(this);
        emptyView.setOrientation(LinearLayout.VERTICAL);
        emptyView.setGravity(Gravity.CENTER);
        emptyView.setPadding(D(40), 0, D(40), D(90));
        emptyView.setAlpha(0f);

        ImageView emptyIcon = new ImageView(this);
        emptyIcon.setImageResource(R.drawable.ic_photo);
        emptyIcon.setColorFilter(0xFF2A4A42);
        emptyView.addView(emptyIcon, new LinearLayout.LayoutParams(D(46), D(46)));

        emptyTitle = textLabel("Nothing here yet", 18, TEXT, Typeface.BOLD);
        emptyTitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        etLp.topMargin = D(16);
        emptyView.addView(emptyTitle, etLp);

        emptySub = textLabel("Open WhatsApp, view a status,\nthen tap reload.", 13, MUTED, Typeface.NORMAL);
        emptySub.setGravity(Gravity.CENTER);
        emptySub.setLineSpacing(D(3), 1f);
        LinearLayout.LayoutParams esLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        esLp.topMargin = D(8);
        emptyView.addView(emptySub, esLp);

        area.addView(emptyView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        emptyView.setOnClickListener(v -> scan(true));
    }

    private void buildBottomBar() {
        bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable barBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00070F0D, 0xF2070F0D, 0xFF070F0D});
        bottomBar.setBackground(barBg);

        FrameLayout.LayoutParams barLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        barLp.gravity = Gravity.BOTTOM;
        root.addView(bottomBar, barLp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(D(16), D(10), D(16), D(2));
        bottomBar.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        reloadBtn = new FrameLayout(this);
        GradientDrawable reloadBg = rounded(0xFF13241F, D(28));
        reloadBg.setStroke(D(1), CARD_STROKE);
        reloadBtn.setBackground(new RippleDrawable(
                ColorStateList.valueOf(0x33FFFFFF), reloadBg, null));
        reloadBtn.setElevation(D(4));
        reloadIcon = new ImageView(this);
        reloadIcon.setImageResource(R.drawable.ic_reload);
        reloadIcon.setColorFilter(ACCENT);
        FrameLayout.LayoutParams riLp = new FrameLayout.LayoutParams(D(22), D(22));
        riLp.gravity = Gravity.CENTER;
        reloadBtn.addView(reloadIcon, riLp);
        LinearLayout.LayoutParams rbLp = new LinearLayout.LayoutParams(D(56), D(56));
        row.addView(reloadBtn, rbLp);
        reloadBtn.setOnClickListener(v -> scan(true));
        pressScale(reloadBtn, 0.90f);

        saveBtn = new FrameLayout(this);
        GradientDrawable saveBg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFF23D8B2, 0xFF10A98C});
        saveBg.setCornerRadius(D(28));
        saveBtn.setBackground(new RippleDrawable(
                ColorStateList.valueOf(0x33043028), saveBg, null));
        saveBtn.setElevation(D(8));

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.HORIZONTAL);
        inner.setGravity(Gravity.CENTER);
        saveIcon = new ImageView(this);
        saveIcon.setImageResource(R.drawable.ic_download);
        saveIcon.setColorFilter(INK);
        inner.addView(saveIcon, new LinearLayout.LayoutParams(D(20), D(20)));
        saveLabel = textLabel("Select to save", 16, INK, Typeface.BOLD);
        LinearLayout.LayoutParams slLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slLp.leftMargin = D(9);
        inner.addView(saveLabel, slLp);
        saveBtn.addView(inner, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(0, D(56), 1f);
        sbLp.leftMargin = D(12);
        row.addView(saveBtn, sbLp);
        saveBtn.setOnClickListener(v -> save());
        pressScale(saveBtn, 0.96f);
        saveBtn.setAlpha(0.55f);

        TextView hint = textLabel("Tap to open · Tap the circle to select", 10, 0xFF5F7A72, Typeface.NORMAL);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, D(7), 0, D(2));
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintLp.topMargin = D(3);
        bottomBar.addView(hint, hintLp);
    }

    private void buildPermission() {
        permOverlay = new FrameLayout(this);
        permOverlay.setBackgroundColor(0xCC040B09);
        permOverlay.setVisibility(View.GONE);
        root.addView(permOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        FrameLayout card = new FrameLayout(this);
        GradientDrawable cardBg = rounded(0xFF0E1D19, D(26));
        cardBg.setStroke(D(1), 0xFF23443B);
        card.setBackground(cardBg);
        card.setElevation(D(18));
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.gravity = Gravity.CENTER;
        cardLp.setMargins(D(24), 0, D(24), 0);
        permOverlay.addView(card, cardLp);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(D(24), D(28), D(24), D(24));
        card.addView(box, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView badge = textLabel("ONE-TIME SETUP", 10, ACCENT, Typeface.BOLD);
        badge.setLetterSpacing(0.18f);
        box.addView(badge);

        TextView title = textLabel("Unlock your statuses", 23, TEXT, Typeface.BOLD);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.topMargin = D(12);
        box.addView(title, tLp);

        TextView body = textLabel(
                "WhatsApp keeps your statuses in a protected folder. Allow all files access once — no notifications, no background service, no ads.",
                13, MUTED, Typeface.NORMAL);
        body.setLineSpacing(D(3), 1f);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bLp.topMargin = D(10);
        box.addView(body, bLp);

        TextView allow = textLabel("Allow all files access", 15, INK, Typeface.BOLD);
        allow.setGravity(Gravity.CENTER);
        GradientDrawable allowBg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFF23D8B2, 0xFF10A98C});
        allowBg.setCornerRadius(D(26));
        allow.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33043028), allowBg, null));
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, D(52));
        aLp.topMargin = D(22);
        box.addView(allow, aLp);
        allow.setOnClickListener(v -> requestAccess());
        pressScale(allow, 0.97f);

        TextView hint = textLabel("Settings → Special app access → All files access", 10, 0xFF5F7A72, Typeface.NORMAL);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hLp.topMargin = D(12);
        box.addView(hint, hLp);
    }

    // ------------------------------------------------------------- animation

    private void playIntro() {
        getWindow().setNavigationBarColor(Color.BLACK);
        IntroView intro = new IntroView(this, () -> {
            getWindow().setNavigationBarColor(BG_BOTTOM);
            animateEntrance();
        });
        root.addView(intro, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        intro.start();
    }

    private void animateEntrance() {
        header.setAlpha(0f);
        header.setTranslationY(-D(18));
        header.animate().alpha(1f).translationY(0f)
                .setDuration(520).setInterpolator(new DecelerateInterpolator(1.6f)).start();

        tabBar.setAlpha(0f);
        tabBar.setTranslationY(D(18));
        tabBar.animate().alpha(1f).translationY(0f).setStartDelay(90)
                .setDuration(480).setInterpolator(new DecelerateInterpolator(1.6f)).start();

        countView.setAlpha(0f);
        countView.animate().alpha(1f).setStartDelay(170).setDuration(400).start();

        bottomBar.setAlpha(0f);
        bottomBar.setTranslationY(D(30));
        bottomBar.animate().alpha(1f).translationY(0f).setStartDelay(220)
                .setDuration(520).setInterpolator(new DecelerateInterpolator(1.6f)).start();
    }

    private void animatePill() {
        if (pillWidth <= 0) return;
        float from = videoTab ? 0f : pillWidth;
        float to = videoTab ? pillWidth : 0f;
        android.animation.ValueAnimator va = android.animation.ValueAnimator.ofFloat(from, to);
        va.setDuration(420);
        va.setInterpolator(new OvershootInterpolator(0.9f));
        va.addUpdateListener(a -> pill.setTranslationX((float) a.getAnimatedValue()));
        va.start();
    }

    private void updateTabColors(boolean animate) {
        int active = INK;
        int inactive = 0xFF86A79D;
        if (animate) {
            tabImg.animate().alpha(0.4f).setDuration(90).withEndAction(() -> {
                tabImg.setTextColor(videoTab ? inactive : active);
                tabImg.animate().alpha(1f).setDuration(140).start();
            }).start();
            tabVid.animate().alpha(0.4f).setDuration(90).withEndAction(() -> {
                tabVid.setTextColor(videoTab ? active : inactive);
                tabVid.animate().alpha(1f).setDuration(140).start();
            }).start();
        } else {
            tabImg.setTextColor(videoTab ? inactive : active);
            tabVid.setTextColor(videoTab ? active : inactive);
        }
    }

    private void switchMode(boolean video) {
        if (videoTab == video) return;
        videoTab = video;
        tabBar.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        animatePill();
        updateTabColors(true);
        int dir = video ? 1 : -1;
        gridWrap.animate().alpha(0f).translationX(-D(14) * dir).setDuration(130)
                .withEndAction(() -> {
                    renderGrid(true, dir);
                    gridWrap.setTranslationX(D(18) * dir);
                    gridWrap.animate().alpha(1f).translationX(0f)
                            .setDuration(260).setInterpolator(new DecelerateInterpolator()).start();
                }).start();
    }

    private void pressScale(View v, float scale) {
        v.setOnTouchListener((view, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    view.animate().scaleX(scale).scaleY(scale)
                            .setDuration(120).setInterpolator(new DecelerateInterpolator()).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    view.animate().scaleX(1f).scaleY(1f)
                            .setDuration(260).setInterpolator(new OvershootInterpolator(0.7f)).start();
                    break;
            }
            return false;
        });
    }

    private void snack(String msg) {
        if (snackView != null) {
            if (snackView.getParent() instanceof ViewGroup) {
                ((ViewGroup) snackView.getParent()).removeView(snackView);
            }
            snackView = null;
        }
        boolean overViewer = viewer != null && viewer.getVisibility() == View.VISIBLE;
        ViewGroup host = overViewer ? viewer : root;
        TextView s = textLabel(msg, 13, TEXT, Typeface.BOLD);
        GradientDrawable bg = rounded(0xFF152722, D(22));
        bg.setStroke(D(1), 0xFF2A5047);
        s.setBackground(bg);
        s.setPadding(D(18), D(12), D(18), D(12));
        s.setElevation(D(12));
        s.setAlpha(0f);
        s.setTranslationY(D(24));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        lp.bottomMargin = overViewer ? D(96) : D(108);
        host.addView(s, lp);
        snackView = s;
        s.animate().alpha(1f).translationY(0f).setDuration(280)
                .setInterpolator(new OvershootInterpolator(0.6f)).start();
        ui.postDelayed(() -> {
            if (snackView == s) {
                s.animate().alpha(0f).translationY(D(16)).setDuration(220)
                        .withEndAction(() -> {
                            if (s.getParent() instanceof ViewGroup) {
                                ((ViewGroup) s.getParent()).removeView(s);
                            }
                            if (snackView == s) snackView = null;
                        }).start();
            }
        }, 2400);
    }

    private void setSaveLabel(String s, boolean animate) {
        if (!animate || s.equals(saveLabel.getText().toString())) {
            saveLabel.setText(s);
            return;
        }
        saveLabel.animate().alpha(0f).translationY(-D(6)).setDuration(90)
                .withEndAction(() -> {
                    saveLabel.setText(s);
                    saveLabel.setTranslationY(D(6));
                    saveLabel.animate().alpha(1f).translationY(0f)
                            .setDuration(180).setInterpolator(new DecelerateInterpolator()).start();
                }).start();
    }

    // --------------------------------------------------------------- statuses

    private boolean hasAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        }
        return checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void requestAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                i.setData(Uri.parse("package:" + getPackageName()));
                startActivity(i);
                return;
            } catch (Exception ignored) {
                startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            requestPermissions(new String[]{
                    android.Manifest.permission.READ_EXTERNAL_STORAGE,
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 7);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code == 7) {
            access = hasAccess();
            if (access) {
                hidePermission();
                scan(false);
            } else {
                showPermission(true);
                snack("Access is needed to read WhatsApp statuses");
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean now = hasAccess();
        if (now && !access) {
            access = true;
            hidePermission();
            scan(false);
        } else if (!now && access) {
            access = false;
            showPermission(false);
        }
    }

    private void showPermission(boolean animate) {
        if (countView != null) countView.setText("Access needed to read statuses");
        permOverlay.setVisibility(View.VISIBLE);
        if (!animate) return;
        permOverlay.setAlpha(0f);
        permOverlay.animate().alpha(1f).setDuration(280).start();
        View card = permOverlay.getChildAt(0);
        if (card != null) {
            card.setScaleX(0.92f);
            card.setScaleY(0.92f);
            card.setTranslationY(D(20));
            card.animate().scaleX(1f).scaleY(1f).translationY(0f)
                    .setDuration(420).setInterpolator(new OvershootInterpolator(0.8f)).start();
        }
    }

    private void hidePermission() {
        if (permOverlay.getVisibility() != View.VISIBLE) return;
        View card = permOverlay.getChildAt(0);
        if (card != null) {
            card.animate().scaleX(0.94f).scaleY(0.94f).alpha(0f)
                    .setDuration(220).start();
        }
        permOverlay.animate().alpha(0f).setDuration(240).withEndAction(() -> {
            permOverlay.setVisibility(View.GONE);
            permOverlay.setAlpha(1f);
            if (card != null) {
                card.setAlpha(1f);
                card.setScaleX(1f);
                card.setScaleY(1f);
            }
        }).start();
    }

    private List<String> statusDirs() {
        String base = Environment.getExternalStorageDirectory().getAbsolutePath();
        LinkedHashSet<String> out = new LinkedHashSet<>();
        String[][] apps = {
                {"com.whatsapp", "WhatsApp"},
                {"com.whatsapp.w4b", "WhatsApp Business"}
        };
        for (String[] app : apps) {
            String media = base + "/Android/media/" + app[0] + "/" + app[1] + "/Media";
            out.add(media + "/.Statuses");
            out.add(media + "/Statuses");
            String legacy = base + "/" + app[1] + "/Media";
            out.add(legacy + "/.Statuses");
            out.add(legacy + "/Statuses");
            File appDir = new File(base + "/" + app[1]);
            File[] children = appDir.listFiles();
            if (children != null) {
                for (File child : children) {
                    if (!child.isDirectory()) continue;
                    File hidden = new File(child, "Media/.Statuses");
                    if (hidden.exists()) out.add(hidden.getAbsolutePath());
                    File plain = new File(child, "Media/Statuses");
                    if (plain.exists()) out.add(plain.getAbsolutePath());
                }
            }
        }
        return new ArrayList<>(out);
    }

    private void scan(boolean userTriggered) {
        if (!access) {
            showPermission(true);
            return;
        }
        if (viewer != null && viewer.getVisibility() == View.VISIBLE) closeViewer();
        if (scanning) return;
        scanning = true;
        if (userTriggered) {
            reloadIcon.animate().rotationBy(360f).setDuration(650)
                    .setInterpolator(new DecelerateInterpolator()).start();
            reloadBtn.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        }
        countView.animate().alpha(0.4f).setDuration(150).start();
        countView.setText("Scanning statuses…");

        pool.execute(() -> {
            List<File> found = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            for (String dir : statusDirs()) {
                File[] files = new File(dir).listFiles();
                if (files == null) continue;
                for (File f : files) {
                    if (!f.isFile() || !isStatusFile(f)) continue;
                    if (seen.add(f.getAbsolutePath())) found.add(f);
                }
            }
            Collections.sort(found, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
            ui.post(() -> {
                scanning = false;
                allFiles.clear();
                allFiles.addAll(found);
                // drop selections that no longer exist
                selected.retainAll(pathsOf(found));
                collapseEmpty();
                renderGrid(true, 0);
                countView.animate().alpha(1f).setDuration(250).start();
                if (userTriggered) {
                    snack(found.isEmpty() ? "No statuses found — open WhatsApp first"
                            : "Refreshed · " + found.size() + " found");
                }
            });
        });
    }

    private Set<String> pathsOf(List<File> files) {
        Set<String> s = new HashSet<>();
        for (File f : files) s.add(f.getAbsolutePath());
        return s;
    }

    private static boolean isStatusFile(File f) {
        String n = f.getName().toLowerCase(Locale.US);
        return n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png")
                || n.endsWith(".webp") || n.endsWith(".mp4") || n.endsWith(".3gp")
                || n.endsWith(".mkv") || n.endsWith(".webm");
    }

    private static boolean isVideo(File f) {
        String n = f.getName().toLowerCase(Locale.US);
        return n.endsWith(".mp4") || n.endsWith(".3gp") || n.endsWith(".mkv") || n.endsWith(".webm");
    }

    private void collapseEmpty() {
        // keeps the layout stable before the animated rebuild
        gridWrap.animate().alpha(0f).setDuration(80).start();
    }

    private void renderGrid(boolean animateIn, int direction) {
        gridWrap.removeAllViews();
        holders.clear();
        shownFiles.clear();
        for (File f : allFiles) {
            if (isVideo(f) == videoTab) shownFiles.add(f);
        }

        int images = 0, videos = 0;
        for (File f : allFiles) {
            if (isVideo(f)) videos++; else images++;
        }
        String counts = images + (images == 1 ? " image" : " images")
                + "  ·  " + videos + (videos == 1 ? " video" : " videos");
        if (!selected.isEmpty()) counts += "  ·  " + selected.size() + " selected";
        countView.setText(counts);

        boolean empty = shownFiles.isEmpty();
        emptyView.setVisibility(empty ? View.VISIBLE : View.GONE);
        gridWrap.setVisibility(empty ? View.GONE : View.VISIBLE);

        if (empty) {
            emptyTitle.setText(videoTab ? "No videos right now" : "No images right now");
            emptySub.setText("Open WhatsApp, view a status,\nthen tap reload.");
            emptyView.setAlpha(0f);
            emptyView.setScaleX(0.94f);
            emptyView.setScaleY(0.94f);
            emptyView.animate().alpha(1f).scaleX(1f).scaleY(1f)
                    .setDuration(420).setInterpolator(new DecelerateInterpolator(1.4f)).start();
        } else {
            buildCards(animateIn);
        }
        gridWrap.animate().alpha(1f).setDuration(180).start();
        updateSaveLabel(false);
    }

    private void buildCards(boolean animateIn) {
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int cellW = (screenW - D(28) - D(24)) / 2;
        int cellH = (int) (cellW * 1.34f);

        LinearLayout row = null;
        for (int i = 0; i < shownFiles.size(); i++) {
            if (i % 2 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                gridWrap.addView(row, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            File file = shownFiles.get(i);
            View card = createCard(file, cellW, cellH);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, cellH, 1f);
            lp.setMargins(D(6), D(6), D(6), D(6));
            row.addView(card, lp);

            if (animateIn) {
                card.setAlpha(0f);
                card.setTranslationY(D(28));
                card.setScaleX(0.95f);
                card.setScaleY(0.95f);
                card.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                        .setStartDelay(Math.min(i * 45, 360))
                        .setDuration(430)
                        .setInterpolator(new DecelerateInterpolator(1.5f))
                        .start();
            }
        }
        // keep grid height, add breathing room at the end
        View spacer = new View(this);
        gridWrap.addView(spacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, D(4)));
    }

    private View createCard(File file, int cellW, int cellH) {
        Holder h = new Holder();
        h.file = file;
        h.tag = file.getAbsolutePath();
        holders.add(h);

        FrameLayout card = new FrameLayout(this);
        card.setTag(h);
        h.card = card;

        GradientDrawable bg = rounded(CARD, D(20));
        bg.setStroke(D(1), CARD_STROKE);
        h.bg = bg;
        card.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22FFFFFF), bg, null));
        card.setClipToOutline(true);
        card.setElevation(D(2));
        card.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), D(20));
            }
        });

        ImageView img = new ImageView(this);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setAlpha(0f);
        card.addView(img, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        h.image = img;

        View scrim = new View(this);
        GradientDrawable scrimBg = new GradientDrawable(
                GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{0xE6030A08, 0x00030A08});
        scrim.setBackground(scrimBg);
        FrameLayout.LayoutParams scrimLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) (cellH * 0.42f));
        scrimLp.gravity = Gravity.BOTTOM;
        card.addView(scrim, scrimLp);

        TextView time = textLabel(ago(file.lastModified()), 11, 0xFFD8EFE8, Typeface.BOLD);
        FrameLayout.LayoutParams timeLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        timeLp.gravity = Gravity.BOTTOM | Gravity.START;
        timeLp.setMargins(D(11), 0, 0, D(10));
        card.addView(time, timeLp);

        TextView badge = textLabel(isVideo(file) ? "VIDEO" : "PHOTO", 9, 0xFFF2FFFA, Typeface.BOLD);
        badge.setLetterSpacing(0.08f);
        GradientDrawable badgeBg = rounded(0x66040C0A, D(9));
        badge.setBackground(badgeBg);
        badge.setPadding(D(7), D(4), D(7), D(4));
        FrameLayout.LayoutParams badgeLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.gravity = Gravity.TOP | Gravity.START;
        badgeLp.setMargins(D(9), D(9), 0, 0);
        card.addView(badge, badgeLp);

        if (isVideo(file)) {
            FrameLayout play = new FrameLayout(this);
            GradientDrawable playBg = new GradientDrawable();
            playBg.setShape(GradientDrawable.OVAL);
            playBg.setColor(0x59040C0A);
            play.setBackground(playBg);
            ImageView playIcon = new ImageView(this);
            playIcon.setImageResource(R.drawable.ic_play);
            playIcon.setColorFilter(0xFFFFFFFF);
            FrameLayout.LayoutParams piLp = new FrameLayout.LayoutParams(D(18), D(18));
            piLp.gravity = Gravity.CENTER;
            play.addView(playIcon, piLp);
            FrameLayout.LayoutParams playLp = new FrameLayout.LayoutParams(D(46), D(46));
            playLp.gravity = Gravity.CENTER;
            card.addView(play, playLp);
        }

        h.checkWrap = new FrameLayout(this);
        h.checkWrap.setBackground(ovalStroke(0xB3FFFFFF, D(1.4f)));
        h.check = new ImageView(this);
        h.check.setImageResource(R.drawable.ic_check);
        h.check.setColorFilter(INK);
        h.check.setVisibility(View.INVISIBLE);
        FrameLayout.LayoutParams cLp = new FrameLayout.LayoutParams(D(14), D(14));
        cLp.gravity = Gravity.CENTER;
        h.checkWrap.addView(h.check, cLp);

        FrameLayout hit = new FrameLayout(this);
        hit.setClickable(true);
        hit.setOnClickListener(v -> toggle(h));
        FrameLayout.LayoutParams cwLp = new FrameLayout.LayoutParams(D(28), D(28));
        cwLp.gravity = Gravity.CENTER;
        hit.addView(h.checkWrap, cwLp);
        FrameLayout.LayoutParams hitLp = new FrameLayout.LayoutParams(D(46), D(46));
        hitLp.gravity = Gravity.TOP | Gravity.END;
        card.addView(hit, hitLp);

        h.selected = selected.contains(h.tag);
        applySelection(h, false);

        card.setOnClickListener(v -> openViewer(h));
        card.setOnLongClickListener(v -> {
            toggle(h);
            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            return true;
        });
        pressCard(card, h);

        loadThumb(h);
        return card;
    }

    private void pressCard(View card, Holder h) {
        card.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(0.96f).scaleY(0.96f)
                            .setDuration(110).setInterpolator(new DecelerateInterpolator()).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1f).scaleY(1f)
                            .setDuration(300).setInterpolator(new OvershootInterpolator(0.9f)).start();
                    break;
            }
            return false;
        });
    }

    private void toggle(Holder h) {
        String path = h.tag;
        if (selected.contains(path)) selected.remove(path);
        else selected.add(path);

        h.card.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        applySelection(h, true);
        updateCountsOnly();
        updateSaveLabel(true);
    }

    private void applySelection(Holder h, boolean animate) {
        boolean sel = selected.contains(h.tag);
        h.selected = sel;
        h.bg.setStroke(D(sel ? 2 : 1), sel ? ACCENT : CARD_STROKE);

        Drawable bg = sel ? oval(ACCENT) : ovalStroke(0xB3FFFFFF, D(1.4f));
        h.checkWrap.setBackground(bg);

        if (sel) {
            h.check.setVisibility(View.VISIBLE);
            if (animate) {
                h.checkWrap.setScaleX(0.3f);
                h.checkWrap.setScaleY(0.3f);
                h.checkWrap.animate().scaleX(1f).scaleY(1f)
                        .setDuration(340).setInterpolator(new OvershootInterpolator(1.2f)).start();
                h.check.setScaleX(0.2f);
                h.check.setScaleY(0.2f);
                h.check.animate().scaleX(1f).scaleY(1f)
                        .setDuration(300).setInterpolator(new OvershootInterpolator(1.4f)).start();
            } else {
                h.checkWrap.setScaleX(1f);
                h.checkWrap.setScaleY(1f);
                h.check.setScaleX(1f);
                h.check.setScaleY(1f);
            }
        } else {
            if (animate && h.check.getVisibility() == View.VISIBLE) {
                h.check.animate().scaleX(0.2f).scaleY(0.2f).setDuration(130).start();
                h.checkWrap.animate().scaleX(0.75f).scaleY(0.75f).setDuration(150)
                        .withEndAction(() -> h.check.setVisibility(View.INVISIBLE)).start();
            } else {
                h.check.setVisibility(View.INVISIBLE);
                h.checkWrap.setScaleX(1f);
                h.checkWrap.setScaleY(1f);
            }
        }
    }

    // ---------------------------------------------------------------- viewer

    private void ensureViewer() {
        if (viewer != null) return;

        viewer = new FrameLayout(this);
        viewer.setBackgroundColor(0xFF040B09);
        viewer.setVisibility(View.GONE);
        root.addView(viewer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        viewerStage = new FrameLayout(this);
        viewer.addView(viewerStage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        viewerImage = new ImageView(this);
        viewerImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        viewerImage.setAlpha(0f);
        viewerStage.addView(viewerImage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        viewerVideo = new VideoView(this);
        viewerVideo.setVisibility(View.GONE);
        viewerStage.addView(viewerVideo, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        MediaController controller = new MediaController(this);
        controller.setAnchorView(viewerVideo);
        viewerVideo.setMediaController(controller);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(D(14), D(18), D(16), D(8));
        FrameLayout.LayoutParams topLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        topLp.gravity = Gravity.TOP;
        viewer.addView(top, topLp);

        FrameLayout close = new FrameLayout(this);
        GradientDrawable closeBg = new GradientDrawable();
        closeBg.setShape(GradientDrawable.OVAL);
        closeBg.setColor(0x33FFFFFF);
        close.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44FFFFFF), closeBg, null));
        ImageView x = new ImageView(this);
        x.setImageResource(R.drawable.ic_close);
        x.setColorFilter(TEXT);
        FrameLayout.LayoutParams xLp = new FrameLayout.LayoutParams(D(16), D(16));
        xLp.gravity = Gravity.CENTER;
        close.addView(x, xLp);
        top.addView(close, new LinearLayout.LayoutParams(D(40), D(40)));
        close.setOnClickListener(v -> closeViewer());
        pressScale(close, 0.90f);

        viewerTitle = textLabel("", 14, TEXT, Typeface.BOLD);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleLp.leftMargin = D(12);
        top.addView(viewerTitle, titleLp);

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER);
        bottom.setPadding(D(16), D(10), D(16), D(18));
        FrameLayout.LayoutParams botLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        botLp.gravity = Gravity.BOTTOM;
        viewer.addView(bottom, botLp);

        FrameLayout vSave = new FrameLayout(this);
        GradientDrawable vSaveBg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFF23D8B2, 0xFF10A98C});
        vSaveBg.setCornerRadius(D(26));
        vSave.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33043028), vSaveBg, null));
        LinearLayout vSaveInner = new LinearLayout(this);
        vSaveInner.setOrientation(LinearLayout.HORIZONTAL);
        vSaveInner.setGravity(Gravity.CENTER);
        ImageView vSaveIcon = new ImageView(this);
        vSaveIcon.setImageResource(R.drawable.ic_download);
        vSaveIcon.setColorFilter(INK);
        vSaveInner.addView(vSaveIcon, new LinearLayout.LayoutParams(D(18), D(18)));
        TextView vSaveText = textLabel("Save", 15, INK, Typeface.BOLD);
        LinearLayout.LayoutParams vstLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vstLp.leftMargin = D(8);
        vSaveInner.addView(vSaveText, vstLp);
        vSave.addView(vSaveInner, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        vSave.setOnClickListener(v -> saveCurrentFromViewer());
        pressScale(vSave, 0.96f);
        LinearLayout.LayoutParams vsLp = new LinearLayout.LayoutParams(0, D(52), 1f);
        bottom.addView(vSave, vsLp);

        FrameLayout vSelect = new FrameLayout(this);
        GradientDrawable vSelBg = rounded(0xFF13241F, D(26));
        vSelBg.setStroke(D(1), CARD_STROKE);
        vSelect.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), vSelBg, null));
        viewerSelectLabel = textLabel("Select", 15, TEXT, Typeface.BOLD);
        vSelect.addView(viewerSelectLabel, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        vSelect.setOnClickListener(v -> toggleViewerSelection());
        pressScale(vSelect, 0.96f);
        LinearLayout.LayoutParams vselLp = new LinearLayout.LayoutParams(0, D(52), 1f);
        vselLp.leftMargin = D(10);
        bottom.addView(vSelect, vselLp);

        viewer.setOnApplyWindowInsetsListener((v, insets) -> {
            top.setPadding(D(14), insets.getSystemWindowInsetTop() + D(10), D(16), D(8));
            bottom.setPadding(D(16), D(10), D(16), insets.getSystemWindowInsetBottom() + D(16));
            return insets;
        });
        viewer.requestApplyInsets();

        // Swipes are detected in dispatchTouchEvent so they work over the
        // image, the video and the controls alike.
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (viewer != null && viewer.getVisibility() == View.VISIBLE) {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    viewerDownX = ev.getX();
                    viewerDownY = ev.getY();
                    break;
                case MotionEvent.ACTION_UP:
                    float dx = ev.getX() - viewerDownX;
                    float dy = ev.getY() - viewerDownY;
                    if (Math.abs(dx) > D(44) && Math.abs(dx) > Math.abs(dy) * 1.2f) {
                        viewerGo(dx < 0 ? 1 : -1);
                    }
                    break;
                default:
                    break;
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    private void openViewer(Holder h) {
        int index = shownFiles.indexOf(h.file);
        if (index < 0) return;
        ensureViewer();
        viewer.setVisibility(View.VISIBLE);
        viewer.setAlpha(0f);
        viewerStage.setScaleX(0.94f);
        viewerStage.setScaleY(0.94f);
        showAt(index);
        viewer.animate().alpha(1f).setDuration(220).start();
        viewerStage.animate().scaleX(1f).scaleY(1f).setDuration(420)
                .setInterpolator(new OvershootInterpolator(0.7f)).start();
    }

    private void showAt(int index) {
        if (viewer == null || viewer.getVisibility() != View.VISIBLE) return;
        if (index < 0 || index >= shownFiles.size()) return;
        viewerIndex = index;
        File file = shownFiles.get(index);
        boolean video = isVideo(file);

        stopVideo();
        viewerTitle.setText((video ? "Video" : "Photo") + "  ·  "
                + (index + 1) + " / " + shownFiles.size());

        viewerImage.setImageDrawable(null);
        viewerImage.setAlpha(0f);
        viewerImage.setVisibility(video ? View.GONE : View.VISIBLE);

        if (video) {
            viewerVideo.setVisibility(View.VISIBLE);
            viewerVideo.setVideoPath(file.getAbsolutePath());
            viewerVideo.setOnPreparedListener(mp -> {
                mp.setLooping(false);
                viewerVideo.start();
            });
            viewerVideo.seekTo(1);
        } else {
            final int at = index;
            pool.execute(() -> {
                Bitmap b = decode(file, 1800);
                ui.post(() -> {
                    if (viewerIndex != at || viewer.getVisibility() != View.VISIBLE) return;
                    viewerImage.setImageBitmap(b);
                    viewerImage.animate().alpha(1f).setDuration(280).start();
                });
            });
        }
        updateViewerSelect();
    }

    private void viewerGo(int dir) {
        if (viewerIndex < 0 || shownFiles.size() < 2) return;
        final int next = (viewerIndex + dir + shownFiles.size()) % shownFiles.size();
        stopVideo();
        viewerStage.animate().alpha(0f).translationX(-dir * D(36)).setDuration(130)
                .withEndAction(() -> {
                    viewerStage.setTranslationX(dir * D(36));
                    showAt(next);
                    viewerStage.animate().alpha(1f).translationX(0f)
                            .setDuration(260).setInterpolator(new DecelerateInterpolator()).start();
                }).start();
    }

    private void stopVideo() {
        if (viewerVideo == null) return;
        try {
            viewerVideo.stopPlayback();
        } catch (Throwable ignored) {
        }
        viewerVideo.setVisibility(View.GONE);
    }

    private void closeViewer() {
        if (viewer == null || viewer.getVisibility() != View.VISIBLE) return;
        stopVideo();
        viewerStage.animate().scaleX(0.96f).scaleY(0.96f).setDuration(200).start();
        viewer.animate().alpha(0f).setDuration(200).withEndAction(() -> {
            viewer.setVisibility(View.GONE);
            viewerImage.setImageDrawable(null);
            viewerIndex = -1;
            viewerStage.setScaleX(1f);
            viewerStage.setScaleY(1f);
            viewerStage.setTranslationX(0f);
            viewerStage.setAlpha(1f);
        }).start();
    }

    private Holder holderFor(File file) {
        for (Holder h : holders) {
            if (h.file.equals(file)) return h;
        }
        return null;
    }

    private void toggleViewerSelection() {
        if (viewerIndex < 0) return;
        File file = shownFiles.get(viewerIndex);
        Holder h = holderFor(file);
        if (h != null) {
            toggle(h);
        } else {
            String path = file.getAbsolutePath();
            if (selected.contains(path)) selected.remove(path);
            else selected.add(path);
            updateCountsOnly();
            updateSaveLabel(true);
        }
        updateViewerSelect();
    }

    private void updateViewerSelect() {
        if (viewerSelectLabel == null || viewerIndex < 0) return;
        boolean sel = selected.contains(shownFiles.get(viewerIndex).getAbsolutePath());
        viewerSelectLabel.setText(sel ? "Selected" : "Select");
        viewerSelectLabel.setTextColor(sel ? ACCENT : TEXT);
    }

    private void saveCurrentFromViewer() {
        if (viewerIndex < 0 || saving || viewerSaving) return;
        final File file = shownFiles.get(viewerIndex);
        final int at = viewerIndex;
        viewerSaving = true;
        snack("Saving…");
        pool.execute(() -> {
            boolean ok = saveFile(file);
            ui.post(() -> {
                viewerSaving = false;
                if (viewerIndex != at) return;
                if (ok) {
                    snack("Saved to gallery");
                    viewerStage.animate().scaleX(0.97f).scaleY(0.97f).setDuration(110)
                            .withEndAction(() -> viewerStage.animate().scaleX(1f).scaleY(1f)
                                    .setDuration(280)
                                    .setInterpolator(new OvershootInterpolator(0.9f)).start()).start();
                } else {
                    snack("Could not save");
                }
            });
        });
    }

    private void updateCountsOnly() {
        int images = 0, videos = 0;
        for (File f : allFiles) {
            if (isVideo(f)) videos++; else images++;
        }
        String counts = images + (images == 1 ? " image" : " images")
                + "  ·  " + videos + (videos == 1 ? " video" : " videos");
        if (!selected.isEmpty()) counts += "  ·  " + selected.size() + " selected";
        countView.setText(counts);
    }

    private void updateSaveLabel(boolean animate) {
        if (saving) return;
        int n = selected.size();
        String label = n == 0 ? "Select to save" : "Save " + n;
        setSaveLabel(label, animate);
        saveBtn.animate().alpha(n == 0 ? 0.55f : 1f).setDuration(220).start();
        saveIcon.animate().alpha(n == 0 ? 0.7f : 1f).setDuration(220).start();
    }

    private void nudge(View v) {
        v.animate().translationX(-D(7)).setDuration(55)
                .withEndAction(() -> v.animate().translationX(D(7)).setDuration(70)
                        .withEndAction(() -> v.animate().translationX(0f).setDuration(90)
                                .setInterpolator(new DecelerateInterpolator()).start()).start()).start();
    }

    private void loadThumb(Holder h) {
        Bitmap cached = thumbs.get(h.tag);
        if (cached != null) {
            h.image.setImageBitmap(cached);
            h.image.animate().alpha(1f).setDuration(240).start();
            return;
        }
        pool.execute(() -> {
            Bitmap bmp = decode(h.file, 720);
            if (bmp == null) return;
            thumbs.put(h.tag, bmp);
            ui.post(() -> {
                if (!h.tag.equals(((Holder) h.card.getTag()).tag)) return;
                h.image.setImageBitmap(bmp);
                h.image.animate().alpha(1f).setDuration(320)
                        .setInterpolator(new DecelerateInterpolator()).start();
            });
        });
    }

    private Bitmap decode(File f, int target) {
        try {
            if (isVideo(f)) {
                MediaMetadataRetriever mmr = new MediaMetadataRetriever();
                try {
                    mmr.setDataSource(f.getAbsolutePath());
                    Bitmap b = mmr.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                    if (b == null) b = mmr.getFrameAtTime(-1);
                    return scale(b, target);
                } finally {
                    mmr.release();
                }
            }
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            int sample = 1;
            while (o.outWidth / sample > target * 2 || o.outHeight / sample > target * 2) sample *= 2;
            BitmapFactory.Options d = new BitmapFactory.Options();
            d.inSampleSize = sample;
            d.inPreferredConfig = Bitmap.Config.RGB_565;
            return scale(BitmapFactory.decodeFile(f.getAbsolutePath(), d), target);
        } catch (Throwable t) {
            return null;
        }
    }

    private Bitmap scale(Bitmap b, int target) {
        if (b == null) return null;
        int w = b.getWidth(), h = b.getHeight();
        int large = Math.max(w, h);
        if (large <= target) return b;
        float k = target / (float) large;
        Bitmap out = Bitmap.createScaledBitmap(b, Math.max(1, (int) (w * k)),
                Math.max(1, (int) (h * k)), true);
        if (out != b) b.recycle();
        return out;
    }

    private String ago(long millis) {
        long s = Math.max(0, (System.currentTimeMillis() - millis) / 1000);
        if (s < 60) return "just now";
        if (s < 3600) return (s / 60) + "m ago";
        if (s < 86400) return (s / 3600) + "h ago";
        return (s / 86400) + "d ago";
    }

    // ------------------------------------------------------------------ saving

    private void save() {
        if (saving) return;
        if (!access) {
            showPermission(true);
            return;
        }
        ArrayList<File> targets = new ArrayList<>();
        if (selected.isEmpty()) {
            snack("Select a status first");
            nudge(saveBtn);
            return;
        }
        for (File f : allFiles) {
            if (selected.contains(f.getAbsolutePath())) targets.add(f);
        }
        if (targets.isEmpty()) {
            snack("Nothing to save");
            return;
        }

        saving = true;
        saveBtn.setEnabled(false);
        saveIcon.animate().alpha(0f).setDuration(120).start();
        setSaveLabel("Saving…", true);
        saveBtn.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);

        final int total = targets.size();
        pool.execute(() -> {
            int ok = 0;
            for (File f : targets) {
                if (saveFile(f)) ok++;
            }
            final int done = ok;
            ui.post(() -> {
                saving = false;
                saveBtn.setEnabled(true);
                saveIcon.animate().alpha(1f).setDuration(150).start();
                if (!selected.isEmpty()) {
                    selected.clear();
                    for (Holder h : holders) applySelection(h, true);
                    updateCountsOnly();
                }
                updateSaveLabel(true);
                if (done > 0) {
                    saveBtn.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                    snack(done == total
                            ? (done == 1 ? "Saved to gallery" : "Saved " + done + " statuses")
                            : "Saved " + done + " of " + total);
                    saveBtn.animate().scaleX(0.94f).scaleY(0.94f).setDuration(110)
                            .withEndAction(() -> saveBtn.animate().scaleX(1f).scaleY(1f)
                                    .setDuration(320)
                                    .setInterpolator(new OvershootInterpolator(1f)).start()).start();
                } else {
                    snack("Could not save files");
                }
            });
        });
    }

    private boolean saveFile(File src) {
        String name = src.getName();
        String mime = mimeOf(name);
        boolean video = mime.startsWith("video/");
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                v.put(MediaStore.MediaColumns.MIME_TYPE, mime);
                v.put(MediaStore.MediaColumns.RELATIVE_PATH,
                        (video ? Environment.DIRECTORY_MOVIES : Environment.DIRECTORY_PICTURES) + "/WSS");
                v.put(MediaStore.MediaColumns.IS_PENDING, 1);
                Uri collection = video
                        ? MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                        : MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, uniqueMediaName(collection, name));
                Uri item = getContentResolver().insert(collection, v);
                if (item == null) return false;
                try (InputStream in = new FileInputStream(src);
                     OutputStream out = getContentResolver().openOutputStream(item)) {
                    if (out == null) return false;
                    copy(in, out);
                }
                ContentValues done = new ContentValues();
                done.put(MediaStore.MediaColumns.IS_PENDING, 0);
                getContentResolver().update(item, done, null, null);
                return true;
            }
            File dir = new File(Environment.getExternalStoragePublicDirectory(
                    video ? Environment.DIRECTORY_MOVIES : Environment.DIRECTORY_PICTURES), "WSS");
            if (!dir.exists() && !dir.mkdirs()) return false;
            File dest = unique(dir, name);
            try (InputStream in = new FileInputStream(src);
                 OutputStream out = new FileOutputStream(dest)) {
                copy(in, out);
            }
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private String uniqueMediaName(Uri collection, String name) {
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";
        String candidate = name;
        int i = 1;
        while (mediaNameExists(collection, candidate)) {
            candidate = base + " (" + i++ + ")" + ext;
        }
        return candidate;
    }

    private boolean mediaNameExists(Uri collection, String name) {
        try (android.database.Cursor c = getContentResolver().query(collection,
                new String[]{MediaStore.MediaColumns._ID},
                MediaStore.MediaColumns.DISPLAY_NAME + "=?",
                new String[]{name}, null)) {
            return c != null && c.getCount() > 0;
        } catch (Throwable t) {
            return false;
        }
    }

    private static File unique(File dir, String name) {        File f = new File(dir, name);
        if (!f.exists()) return f;
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";
        int i = 1;
        while (f.exists()) f = new File(dir, base + " (" + i++ + ")" + ext);
        return f;
    }

    private static String mimeOf(String name) {
        String n = name.toLowerCase(Locale.US);
        if (n.endsWith(".mp4")) return "video/mp4";
        if (n.endsWith(".3gp")) return "video/3gpp";
        if (n.endsWith(".mkv")) return "video/x-matroska";
        if (n.endsWith(".webm")) return "video/webm";
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".webp")) return "image/webp";
        return "image/jpeg";
    }

    private static void copy(InputStream in, OutputStream out) throws Exception {
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        out.flush();
    }

    @Override
    public void onBackPressed() {
        if (viewer != null && viewer.getVisibility() == View.VISIBLE) {
            closeViewer();
            return;
        }
        if (!selected.isEmpty()) {
            selected.clear();
            for (Holder h : holders) applySelection(h, true);
            updateCountsOnly();
            updateSaveLabel(true);
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (viewerVideo != null && viewerVideo.isPlaying()) {
            viewerVideo.pause();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (viewerVideo != null) {
            try {
                viewerVideo.stopPlayback();
            } catch (Throwable ignored) {
            }
        }
        pool.shutdownNow();
        ui.removeCallbacksAndMessages(null);
    }

    // ----------------------------------------------------------------- helpers

    private int D(float dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    private TextView textLabel(String s, float size, int color, int style) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(Typeface.create("sans-serif", style));
        t.setIncludeFontPadding(false);
        return t;
    }

    private GradientDrawable rounded(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
    }

    private GradientDrawable oval(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        return g;
    }

    private GradientDrawable ovalStroke(int color, float width) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0x33040C0A);
        g.setStroke(Math.max(1, (int) width), color);
        return g;
    }

    private GradientDrawable gradient(int[] colors, GradientDrawable.Orientation o, float radius) {
        GradientDrawable g = new GradientDrawable(o, colors);
        if (radius > 0) g.setCornerRadius(radius);
        return g;
    }
}

package com.glitched.statussaver;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;

/**
 * Native port of the WSS splash intro: obsidian squircle, tri-arc status ring,
 * download arrow, masked wordmark and the Gl1tched footer.
 *
 * The design is authored on a 6s timeline and plays slightly faster (0.85x,
 * about 5.1s) so cold launch stays snappy. The black backdrop fades with the
 * hero during the last beat, cross-dissolving straight into the app instead of
 * lingering as a black screen. Tapping anywhere skips it.
 */
class IntroView extends View {

    private static final float K = 0.85f;                 // slight speed-up
    private static final float DUR = 6f * K;              // seconds
    private static final float EXIT_START = 5.28f * K;    // crossfade begins
    private static final int BLACK = 0xFF000000;

    private final Runnable onDone;
    private final float density;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();

    private ValueAnimator anim;
    private boolean dismissing;
    private boolean done;
    private boolean entranceStarted;
    private float skip = 1f;
    private float t;

    IntroView(Context ctx, Runnable onDone) {
        super(ctx);
        this.onDone = onDone;
        this.density = ctx.getResources().getDisplayMetrics().density;
        setClickable(true);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        dot.setStyle(Paint.Style.FILL);
    }

    void start() {
        anim = ValueAnimator.ofFloat(0f, DUR);
        anim.setDuration((long) (DUR * 1000f));
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(a -> {
            t = (float) a.getAnimatedValue();
            if (t >= EXIT_START) startEntrance();
            invalidate();
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator a) {
                if (!dismissing) dismiss();
            }
        });
        anim.start();
    }

    private void startEntrance() {
        if (entranceStarted) return;
        entranceStarted = true;
        if (onDone != null) onDone.run();
    }

    void dismiss() {
        if (dismissing || done) return;
        dismissing = true;
        if (anim != null) anim.cancel();
        // The app is already entering while the hero fades, so the hand-off is seamless.
        startEntrance();

        // Natural finish: the backdrop is already transparent, remove instantly.
        if (t >= DUR - 0.001f) {
            finish();
            return;
        }

        ValueAnimator fade = ValueAnimator.ofFloat(1f, 0f);
        fade.setDuration(140);
        fade.addUpdateListener(a -> {
            skip = (float) a.getAnimatedValue();
            invalidate();
        });
        fade.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator a) {
                finish();
            }
        });
        fade.start();
    }

    private void finish() {
        if (done) return;
        done = true;
        if (getParent() instanceof ViewGroup) {
            ((ViewGroup) getParent()).removeView(IntroView.this);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            dismiss();
            return true;
        }
        return true;
    }

    private float dp(float v) { return v * density; }

    private static float clamp(float v, float a, float b) {
        return v < a ? a : (v > b ? b : v);
    }

    private static float prog(float t, float a, float b) {
        if (b <= a) return t >= b ? 1f : 0f;
        return clamp((t - a) / (b - a), 0f, 1f);
    }

    private static float expo(float x) {
        return x >= 1f ? 1f : 1f - (float) Math.pow(2, -10 * x);
    }

    private static float quint(float x) {
        float u = 1f - x;
        return 1f - u * u * u * u * u;
    }

    private static float smooth(float x) {
        return x * x * (3f - 2f * x);
    }

    private static float mix(float a, float b, float x) {
        return a + (b - a) * x;
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        fill.setShader(null);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(BLACK);
        float bg = skip * (1f - quint(prog(t, EXIT_START, 6f * K)));
        fill.setAlpha((int) (255 * bg));
        c.drawRect(0, 0, w, h, fill);
        fill.setAlpha(255);

        float card = clamp(w * 0.24f, dp(88), dp(112));
        float wssSize = dp(38);
        float lineH = wssSize * 1.05f;
        float subSize = dp(11);
        float gap = dp(26);
        float blockH = card + gap + lineH + dp(9) + subSize * 1.2f;
        float blockCenter = h * 0.5f - h * 0.045f;

        float exit = quint(prog(t, 5.28f * K, 6f * K));
        float alphaAll = (1f - exit) * skip;

        c.save();
        float sc = 1f - 0.025f * exit;
        c.scale(sc, sc, w / 2f, h / 2f);

        // ------------------------------------------------------------ icon
        float reveal = expo(prog(t, 0.30f * K, 0.852f * K));
        float lift = dp(14) * (1f - expo(prog(t, 0.702f * K, 1.302f * K)));
        float iconScale = mix(0.86f, 1f, reveal);
        float cx = w / 2f;
        float cy = blockCenter - blockH / 2f + card / 2f + lift;
        float half = card * iconScale / 2f;

        float iconAlpha = clamp(prog(t, 0.30f * K, 0.55f * K), 0f, 1f) * alphaAll;
        if (reveal > 0.01f && iconAlpha > 0.01f) {
            drawIcon(c, cx, cy, half, iconAlpha);
        }

        // ------------------------------------------------------------ wordmark
        float wp = expo(prog(t, 0.702f * K, 1.23f * K));
        float wssTop = blockCenter - blockH / 2f + card + gap;
        if (wp > 0.01f) {
            drawWss(c, w, wssTop, wssSize, lineH, wp, alphaAll);
        }

        // ------------------------------------------------------------ subtitle
        float sp = expo(prog(t, 0.822f * K, 1.35f * K));
        float subTop = wssTop + lineH + dp(9);
        if (sp > 0.01f) {
            drawSub(c, w, subTop, subSize, sp, alphaAll);
        }

        // ------------------------------------------------------------ footer
        float fp = expo(prog(t, 0f, 1.20f * K));
        if (fp > 0.01f) {
            drawFooter(c, w, h, fp, alphaAll);
        }

        c.restore();

    }

    // ------------------------------------------------------------------ icon

    private void drawIcon(Canvas c, float cx, float cy, float half, float alpha) {
        float size = half * 2f;
        float radius = size * 0.24f;

        rect.set(cx - half, cy - half, cx + half, cy + half);
        path.reset();
        path.addRoundRect(rect, radius, radius, Path.Direction.CW);

        int a = (int) (255 * alpha);
        fill.setStyle(Paint.Style.FILL);
        fill.setShader(new LinearGradient(rect.left, rect.top, rect.right, rect.bottom,
                new int[]{0xFF181A21, 0xFF0D0E13, 0xFF08090D},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        fill.setAlpha(a);
        c.drawPath(path, fill);
        fill.setShader(null);
        fill.setAlpha(255);

        // glass sheen, 1.44s -> 2.76s (scaled)
        float shp = prog(t, 1.44f * K, 2.76f * K);
        if (shp > 0f && shp < 1f) {
            float ss = smooth(shp);
            float pos = mix(-1.15f, 1.15f, ss) * size;
            float band = size * 0.55f;

            c.save();
            c.clipPath(path);
            c.rotate(-28f, cx, cy);
            float bandHalf = band / 2f;
            int edge = (int) (74 * alpha);
            fill.setShader(new LinearGradient(cx + pos - bandHalf, 0, cx + pos + bandHalf, 0,
                    new int[]{0x00FFFFFF, (edge << 24) | 0x00FFFFFF, 0x00FFFFFF},
                    new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(cx + pos - bandHalf, cy - size, cx + pos + bandHalf, cy + size, fill);
            fill.setShader(null);
            fill.setAlpha(255);
            c.restore();
        }

        // rim
        line.setColor(0x463F4A54);
        line.setAlpha(a);
        line.setStrokeWidth(dp(1.3f));
        c.drawPath(path, line);
        line.setAlpha(255);

        // emblem
        float u = size * 0.72f / 100f;
        float rot = mix(-65f, 0f, expo(prog(t, 0f, 0.648f * K)));
        float arcP = expo(prog(t, 0f, 0.648f * K));
        float arcAlpha = clamp(prog(t, 0f, 0.06f * K), 0f, 1f) * alpha;

        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(3.1f * u);
        line.setStrokeCap(Paint.Cap.ROUND);
        float r = 36f * u;
        int[] colors = {0xFF22B573, 0xFFD9D9E0, 0xFF7E7E88};
        float[] starts = {-78f, 42f, 162f};
        for (int i = 0; i < 3; i++) {
            line.setColor(colors[i]);
            line.setAlpha((int) (255 * arcAlpha));
            c.drawArc(cx - r, cy - r, cx + r, cy + r, starts[i] + rot, 94f * arcP, false, line);
        }

        // arrow
        float stemP = expo(prog(t, 0.33f * K, 0.75f * K));
        float chevP = expo(prog(t, 0.41f * K, 0.83f * K));
        float trayP = expo(prog(t, 0.45f * K, 0.85f * K));
        float arrowAlpha = clamp(prog(t, 0.30f * K, 0.42f * K), 0f, 1f) * alpha;
        line.setColor(0xFFF7F7FA);
        line.setAlpha((int) (255 * arrowAlpha));
        line.setStrokeWidth(3.4f * u);
        line.setStrokeCap(Paint.Cap.ROUND);

        drawPartial(c, 50f, 34f, 50f, 56f, stemP, cx, cy, u);
        drawPolyline(c, chevP, cx, cy, u, 41.5f, 48.5f, 50f, 57f, 58.5f, 48.5f);
        drawPartial(c, 39f, 65f, 61f, 65f, trayP, cx, cy, u);
        line.setAlpha(255);
    }

    private void drawPartial(Canvas c, float x1, float y1, float x2, float y2,
                             float p, float cx, float cy, float u) {
        if (p <= 0f) return;
        float ax = cx + (x1 - 50f) * u, ay = cy + (y1 - 50f) * u;
        float bx = cx + (x2 - 50f) * u, by = cy + (y2 - 50f) * u;
        float ex = mix(ax, bx, p), ey = mix(ay, by, p);
        c.drawLine(ax, ay, ex, ey, line);
        dot.setColor(line.getColor());
        dot.setAlpha(line.getAlpha());
        c.drawCircle(ex, ey, line.getStrokeWidth() / 2f, dot);
    }

    private void drawPolyline(Canvas c, float p, float cx, float cy, float u,
                              float x1, float y1, float x2, float y2, float x3, float y3) {
        if (p <= 0f) return;
        float l1x = cx + (x1 - 50f) * u, l1y = cy + (y1 - 50f) * u;
        float l2x = cx + (x2 - 50f) * u, l2y = cy + (y2 - 50f) * u;
        float l3x = cx + (x3 - 50f) * u, l3y = cy + (y3 - 50f) * u;
        float len1 = (float) Math.hypot(l2x - l1x, l2y - l1y);
        float len2 = (float) Math.hypot(l3x - l2x, l3y - l2y);
        float total = len1 + len2;
        float want = total * p;
        dot.setColor(line.getColor());
        dot.setAlpha(line.getAlpha());
        if (want <= len1) {
            float f = len1 == 0 ? 0 : want / len1;
            c.drawLine(l1x, l1y, mix(l1x, l2x, f), mix(l1y, l2y, f), line);
        } else {
            c.drawLine(l1x, l1y, l2x, l2y, line);
            c.drawCircle(l2x, l2y, line.getStrokeWidth() / 2f, dot);
            float f = len2 == 0 ? 0 : (want - len1) / len2;
            c.drawLine(l2x, l2y, mix(l2x, l3x, f), mix(l2y, l3y, f), line);
        }
    }

    // ------------------------------------------------------------------ type

    private float trackedWidth(Paint p, String s, float tracking) {
        float total = 0;
        for (int i = 0; i < s.length(); i++) total += p.measureText(s, i, i + 1);
        return total + tracking * (s.length() - 1);
    }

    private void drawTracked(Canvas c, String s, float cx, float baseline,
                             float tracking, float alpha) {
        float total = trackedWidth(text, s, tracking);
        float x = cx - total / 2f;
        for (int i = 0; i < s.length(); i++) {
            c.drawText(s, i, i + 1, x, baseline, text);
            x += text.measureText(s, i, i + 1) + tracking;
        }
    }

    private void drawWss(Canvas c, float w, float top, float size, float lineH,
                         float p, float alpha) {
        text.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        text.setTextSize(size);
        text.setStyle(Paint.Style.FILL);
        text.setColor(0xFFFFFFFF);
        text.setAlpha((int) (255 * alpha * p));

        float tracking = size * 0.14f;
        float rise = (1f - p) * lineH;
        text.setShader(new LinearGradient(0, top, 0, top + size,
                new int[]{0xFFFFFFFF, 0xFFA8A8B2}, null, Shader.TileMode.CLAMP));

        c.save();
        c.clipRect(0, top - dp(4), w, top + lineH);
        Paint.FontMetrics fm = text.getFontMetrics();
        float baseline = top + rise - fm.ascent;
        drawTracked(c, "WSS", w / 2f, baseline, tracking, alpha);
        c.restore();
        text.setShader(null);
        text.setAlpha(255);
    }

    private void drawSub(Canvas c, float w, float top, float size, float p, float alpha) {
        text.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        text.setTextSize(size);
        text.setStyle(Paint.Style.FILL);
        text.setColor(0xFF71717A);
        text.setAlpha((int) (255 * alpha * p));

        float tracking = size * 0.34f;
        float rise = (1f - p) * size * 3f;
        Paint.FontMetrics fm = text.getFontMetrics();
        float baseline = top + rise - fm.ascent;

        c.save();
        c.clipRect(0, top - dp(2), w, top + size * 3f);
        drawTracked(c, "WHATSAPP STATUS SAVER", w / 2f, baseline, tracking, alpha);
        c.restore();
        text.setAlpha(255);
    }

    private void drawFooter(Canvas c, float w, float h, float p, float alpha) {
        float bottom = h - dp(28);
        float glSize = dp(16);
        float glTop = bottom - glSize;
        float fromSize = dp(10);
        float fromTop = glTop - fromSize - dp(8);

        float fromAlpha = p * alpha;
        text.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        text.setTextSize(fromSize);
        text.setStyle(Paint.Style.FILL);
        text.setColor(0xFF5A5A60);
        text.setAlpha((int) (255 * fromAlpha));
        Paint.FontMetrics fm = text.getFontMetrics();
        float baseline = fromTop + dp(4) * (1f - p) - fm.ascent;
        drawTracked(c, "FROM", w / 2f, baseline, fromSize * 0.34f, fromAlpha);

        float tracking = glSize * 0.40f;
        text.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        text.setTextSize(glSize);
        text.setAlpha((int) (255 * alpha));

        float total = trackedWidth(text, "Gl1tched", tracking);
        float left = w / 2f - total / 2f;

        // silver body with a moving white band
        float shp = prog(t, 1.44f * K, 2.76f * K);
        float band = left + mix(-0.2f, 1.2f, shp) * total;
        float span = Math.max(dp(26), total * 0.22f);
        text.setShader(new LinearGradient(band - span, 0, band + span, 0,
                new int[]{0xFF8A8A94, 0xFFF2F2F6, 0xFF8A8A94},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));

        c.save();
        c.translate(0, glTop + dp(5) * (1f - p));
        Paint.FontMetrics gfm = text.getFontMetrics();
        float gb = -gfm.ascent;
        drawTracked(c, "Gl1tched", w / 2f, gb, tracking, alpha);

        // RGB slice glitch bursts
        boolean g1 = t >= 3.36f * K && t <= 3.66f * K;
        boolean g2 = t >= 4.42f * K && t <= 4.52f * K;
        if (g1 || g2) {
            float dy = g1 ? dp(-1) : 0f;
            int bandTop = (int) (gb - glSize * 0.62f);
            int bandBottom = (int) (gb - glSize * 0.18f);

            text.setShader(null);

            text.setColor(0xFF00E5FF);
            text.setAlpha((int) (180 * alpha));
            c.save();
            c.clipRect(left + dp(-6), bandTop + dy, left + total + dp(6), bandBottom + dy);
            c.translate(g1 ? -dp(3) : dp(3), dy);
            drawTracked(c, "Gl1tched", w / 2f, gb, tracking, alpha);
            c.restore();

            text.setColor(0xFFFF2D6F);
            c.save();
            int b2 = (int) (gb - glSize * 0.42f);
            int b3 = (int) (gb + glSize * 0.08f);
            c.clipRect(left + dp(-6), b2 + dy, left + total + dp(6), b3 + dy);
            c.translate(g1 ? dp(3) : -dp(3), dy);
            drawTracked(c, "Gl1tched", w / 2f, gb, tracking, alpha);
            c.restore();
            text.setAlpha((int) (255 * alpha));
            text.setColor(0xFFF2F2F6);
        }
        c.restore();
        text.setShader(null);
        text.setAlpha(255);
    }
}

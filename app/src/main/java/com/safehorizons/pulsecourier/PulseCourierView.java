package com.safehorizons.pulsecourier;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class PulseCourierView extends View implements Runnable {
    private static final int LEVEL_SELECT = 0;
    private static final int READY = 1;
    private static final int PLAYING = 2;
    private static final int LEVEL_COMPLETE = 3;
    private static final int GAME_OVER = 4;

    private static final float TAU = (float) (Math.PI * 2.0);
    private static final int SEGMENTS = 96;
    private static final int RING_POOL_SIZE = 18;
    private static final String PREFS_NAME = "helix-simple";
    private static final String KEY_BEST = "best";
    private static final String KEY_UNLOCKED = "highest_unlocked_level";
    private static final String KEY_LAST_LEVEL = "last_selected_level";
    private static final int DANGER_COLOR = Color.rgb(255, 72, 140);

    private static final LevelConfig[] LEVELS = new LevelConfig[]{
            new LevelConfig(1, 10, 1.26f, 1.42f, 0.36f, 0.48f,
                    new int[]{Color.rgb(64, 242, 214), Color.rgb(86, 170, 255), Color.rgb(120, 246, 162), Color.rgb(255, 111, 214)},
                    Color.rgb(6, 11, 34), Color.rgb(21, 31, 68), Color.rgb(0, 194, 255), Color.rgb(173, 93, 255),
                    Color.rgb(211, 235, 255), Color.rgb(61, 95, 150), Color.rgb(255, 255, 255), Color.rgb(96, 113, 255),
                    Color.rgb(72, 243, 210)),
            new LevelConfig(2, 20, 1.16f, 1.32f, 0.42f, 0.56f,
                    new int[]{Color.rgb(60, 232, 244), Color.rgb(255, 126, 247), Color.rgb(255, 176, 84), Color.rgb(88, 247, 176)},
                    Color.rgb(9, 8, 40), Color.rgb(31, 20, 80), Color.rgb(255, 106, 214), Color.rgb(69, 212, 255),
                    Color.rgb(230, 240, 255), Color.rgb(70, 80, 156), Color.rgb(255, 250, 255), Color.rgb(255, 110, 224),
                    Color.rgb(255, 148, 226)),
            new LevelConfig(3, 30, 1.06f, 1.24f, 0.48f, 0.62f,
                    new int[]{Color.rgb(255, 120, 215), Color.rgb(84, 198, 255), Color.rgb(255, 160, 76), Color.rgb(76, 255, 195)},
                    Color.rgb(18, 8, 38), Color.rgb(44, 14, 76), Color.rgb(255, 111, 120), Color.rgb(0, 223, 255),
                    Color.rgb(240, 230, 255), Color.rgb(86, 74, 154), Color.rgb(255, 255, 255), Color.rgb(255, 133, 88),
                    Color.rgb(255, 149, 109)),
            new LevelConfig(4, 45, 0.98f, 1.16f, 0.54f, 0.68f,
                    new int[]{Color.rgb(255, 152, 71), Color.rgb(255, 89, 182), Color.rgb(88, 223, 255), Color.rgb(134, 255, 116)},
                    Color.rgb(20, 11, 25), Color.rgb(59, 24, 65), Color.rgb(255, 126, 90), Color.rgb(255, 73, 149),
                    Color.rgb(255, 241, 230), Color.rgb(130, 75, 110), Color.rgb(255, 255, 255), Color.rgb(255, 165, 92),
                    Color.rgb(255, 179, 118)),
            new LevelConfig(5, 60, 0.92f, 1.08f, 0.60f, 0.74f,
                    new int[]{Color.rgb(88, 240, 255), Color.rgb(255, 91, 153), Color.rgb(255, 184, 72), Color.rgb(142, 102, 255)},
                    Color.rgb(5, 7, 26), Color.rgb(27, 8, 54), Color.rgb(255, 114, 190), Color.rgb(47, 213, 255),
                    Color.rgb(226, 238, 255), Color.rgb(62, 70, 140), Color.rgb(255, 255, 255), Color.rgb(100, 214, 255),
                    Color.rgb(101, 232, 255))
    };

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Random random = new Random();
    private final List<Ring> rings = new ArrayList<>();
    private final List<Spark> sparks = new ArrayList<>();
    private final SharedPreferences prefs;
    private final RectF[] levelButtonRects = new RectF[LEVELS.length];
    private final RectF primaryButtonRect = new RectF();
    private final RectF secondaryButtonRect = new RectF();
    private final RectF hudMenuRect = new RectF();

    private int state = LEVEL_SELECT;
    private int score;
    private int best;
    private int highestUnlockedLevel;
    private int selectedLevelIndex;
    private boolean running;
    private boolean dragging;
    private boolean pressingMenuButton;
    private float lastTouchX;
    private float towerRotation;
    private float spinVelocity;
    private float ballY;
    private float ballVelocity;
    private float ballRadius;
    private float ringRadius;
    private float ringThickness;
    private float floorGap;
    private long lastFrameNanos;
    private long lastHitTime;

    public PulseCourierView(Context context) {
        super(context);
        setFocusable(true);
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        best = prefs.getInt(KEY_BEST, 0);
        highestUnlockedLevel = Math.max(1, Math.min(LEVELS.length, prefs.getInt(KEY_UNLOCKED, 1)));
        int preferredLevel = prefs.getInt(KEY_LAST_LEVEL, highestUnlockedLevel - 1);
        selectedLevelIndex = clamp(preferredLevel, 0, highestUnlockedLevel - 1);
        textPaint.setColor(Color.WHITE);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(true);
        for (int i = 0; i < levelButtonRects.length; i++) {
            levelButtonRects[i] = new RectF();
        }
    }

    public void resume() {
        if (!running) {
            running = true;
            lastFrameNanos = System.nanoTime();
            post(this);
        }
    }

    public void pause() {
        running = false;
        removeCallbacks(this);
    }

    @Override
    public void run() {
        if (!running) {
            return;
        }
        long now = System.nanoTime();
        float dt = Math.min(0.033f, (now - lastFrameNanos) / 1_000_000_000f);
        lastFrameNanos = now;
        update(dt);
        invalidate();
        postDelayed(this, 16);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        updateMetrics();
        resetLevelScene();
        if (state != LEVEL_SELECT) {
            state = READY;
        }
    }

    private void update(float dt) {
        updateMetrics();
        spinVelocity *= 0.94f;
        towerRotation += spinVelocity * dt;
        updateSparks(dt);

        if (state != PLAYING) {
            return;
        }

        ballVelocity += 1850f * dt;
        float nextY = ballY + ballVelocity * dt;
        long now = System.currentTimeMillis();

        for (Ring ring : new ArrayList<>(rings)) {
            boolean crossing = ballVelocity > 0f
                    && ballY + ballRadius <= ring.y
                    && nextY + ballRadius >= ring.y;
            if (!crossing || now - lastHitTime < 45L) {
                continue;
            }
            lastHitTime = now;
            float ballAngle = normalize((float) Math.PI + towerRotation);
            boolean gap = isInArc(ballAngle, ring.gapCenter, ring.gapSize);
            boolean danger = ring.dangerSize > 0f && isInArc(ballAngle, ring.dangerCenter, ring.dangerSize);

            if (gap) {
                rings.remove(ring);
                score++;
                burst(getWidth() * 0.5f, ring.y, getCurrentLevel().accentColor, 24);
                updateBestIfNeeded();
                if (score >= getCurrentLevel().targetScore) {
                    completeLevel();
                    nextY = ballY;
                }
            } else if (danger) {
                lose();
            } else {
                nextY = ring.y - ballRadius - 2f;
                ballVelocity = -820f;
                burst(getWidth() * 0.5f, nextY + ballRadius, Color.WHITE, 10);
            }
            break;
        }

        ballY = nextY;
        float targetY = getHeight() * 0.27f;
        if (ballY > targetY) {
            float shift = ballY - targetY;
            ballY = targetY;
            for (Ring ring : rings) {
                ring.y -= shift;
            }
            for (Spark spark : sparks) {
                spark.y -= shift;
            }
        }

        rings.removeIf(ring -> ring.y < -floorGap);
        replenishRings();
    }

    private void updateMetrics() {
        int w = Math.max(1, getWidth());
        int h = Math.max(1, getHeight());
        ballRadius = Math.max(22f, w * 0.055f);
        ringRadius = w * 0.34f;
        ringThickness = Math.max(34f, w * 0.095f);
        floorGap = h * 0.13f;
    }

    private void resetLevelScene() {
        int h = Math.max(1, getHeight());
        ballY = h * 0.27f;
        ballVelocity = 0f;
        towerRotation = 0f;
        spinVelocity = 0f;
        score = 0;
        lastHitTime = 0L;
        sparks.clear();
        rings.clear();
        for (int i = 0; i < RING_POOL_SIZE; i++) {
            Ring ring = createRing(i);
            ring.y = h * 0.43f + i * floorGap;
            rings.add(ring);
        }
    }

    private void replenishRings() {
        if (rings.isEmpty()) {
            Ring ring = createRing(0);
            ring.y = Math.max(1, getHeight()) * 0.43f;
            rings.add(ring);
        }
        while (rings.size() < RING_POOL_SIZE) {
            Ring last = rings.get(rings.size() - 1);
            Ring next = createRing(score + rings.size() + getCurrentLevel().levelNumber * 3);
            next.y = last.y + floorGap;
            rings.add(next);
        }
    }

    private Ring createRing(int index) {
        LevelConfig level = getCurrentLevel();
        Ring ring = new Ring();
        ring.gapCenter = random.nextFloat() * TAU;
        ring.gapSize = randomBetween(level.gapSizeMin, level.gapSizeMax);
        ring.dangerCenter = normalize(ring.gapCenter + 1.55f + random.nextFloat() * 2.35f);
        ring.dangerSize = index < 2 ? 0f : randomBetween(level.dangerSizeMin, level.dangerSizeMax);
        ring.color = level.palette[index % level.palette.length];
        return ring;
    }

    private void completeLevel() {
        state = LEVEL_COMPLETE;
        ballVelocity = 0f;
        spinVelocity *= 0.35f;
        burst(getWidth() * 0.5f, ballY, Color.WHITE, 14);
        int unlocked = Math.min(LEVELS.length, Math.max(highestUnlockedLevel, getCurrentLevel().levelNumber + 1));
        if (unlocked != highestUnlockedLevel) {
            highestUnlockedLevel = unlocked;
            prefs.edit().putInt(KEY_UNLOCKED, highestUnlockedLevel).apply();
        }
    }

    private void lose() {
        state = GAME_OVER;
        dragging = false;
        pressingMenuButton = false;
        ballVelocity = -250f;
        burst(getWidth() * 0.5f, ballY, DANGER_COLOR, 42);
        updateBestIfNeeded();
    }

    private void updateBestIfNeeded() {
        if (score > best) {
            best = score;
            prefs.edit().putInt(KEY_BEST, best).apply();
        }
    }

    private void updateSparks(float dt) {
        Iterator<Spark> iterator = sparks.iterator();
        while (iterator.hasNext()) {
            Spark spark = iterator.next();
            spark.life -= dt;
            if (spark.life <= 0f) {
                iterator.remove();
            } else {
                spark.x += spark.vx * dt;
                spark.y += spark.vy * dt;
                spark.vy += 1100f * dt;
            }
        }
    }

    private void burst(float x, float y, int color, int count) {
        for (int i = 0; i < count; i++) {
            Spark spark = new Spark();
            float angle = random.nextFloat() * TAU;
            float speed = 120f + random.nextFloat() * 430f;
            spark.x = x;
            spark.y = y;
            spark.vx = (float) Math.cos(angle) * speed;
            spark.vy = (float) Math.sin(angle) * speed - 120f;
            spark.life = 0.35f + random.nextFloat() * 0.45f;
            spark.maxLife = spark.life;
            spark.color = color;
            sparks.add(spark);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        drawBackground(canvas, w, h);
        drawTower(canvas, w, h);
        drawBall(canvas, w);
        drawSparks(canvas);
        if (state != LEVEL_SELECT) {
            drawHud(canvas, w, h);
        }
        if (state == LEVEL_SELECT) {
            drawLevelSelect(canvas, w, h);
        } else {
            drawOverlay(canvas, w, h);
        }
    }

    private void drawBackground(Canvas canvas, int w, int h) {
        LevelConfig level = getCurrentLevel();
        paint.setShader(new LinearGradient(0, 0, w, h, level.backgroundTop, level.backgroundBottom, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);

        paint.setShader(new RadialGradient(w * 0.22f, h * 0.2f, w * 0.5f,
                withAlpha(level.glowColorA, 185), withAlpha(level.glowColorA, 0), Shader.TileMode.CLAMP));
        canvas.drawCircle(w * 0.22f, h * 0.2f, w * 0.5f, paint);

        paint.setShader(new RadialGradient(w * 0.78f, h * 0.32f, w * 0.42f,
                withAlpha(level.glowColorB, 165), withAlpha(level.glowColorB, 0), Shader.TileMode.CLAMP));
        canvas.drawCircle(w * 0.78f, h * 0.32f, w * 0.42f, paint);

        paint.setShader(null);
        for (int i = 0; i < 20; i++) {
            float x = ((i * 91f) + score * 16f) % Math.max(1, w);
            float y = ((i * 137f) + score * 11f) % Math.max(1, h);
            float radius = 2.8f + (i % 4) * 1.5f;
            paint.setColor(withAlpha(level.accentColor, 46 + (i % 5) * 12));
            canvas.drawCircle(x, y, radius, paint);
        }
    }

    private void drawTower(Canvas canvas, int w, int h) {
        float cx = w * 0.5f;
        LevelConfig level = getCurrentLevel();
        paint.setShader(new LinearGradient(cx - 32f, 0, cx + 32f, 0,
                level.poleLight, level.poleDark, Shader.TileMode.CLAMP));
        RectF pole = new RectF(cx - w * 0.045f, -h, cx + w * 0.045f, h * 2f);
        canvas.drawRoundRect(pole, w * 0.04f, w * 0.04f, paint);
        paint.setShader(null);

        paint.setColor(withAlpha(Color.WHITE, 48));
        canvas.drawRoundRect(new RectF(cx - w * 0.015f, -h, cx + w * 0.015f, h * 2f),
                w * 0.016f, w * 0.016f, paint);

        for (Ring ring : rings) {
            if (ring.y > -floorGap && ring.y < h + floorGap) {
                drawRing(canvas, ring, w, h);
            }
        }
    }

    private void drawRing(Canvas canvas, Ring ring, int w, int h) {
        float scale = perspective(ring.y, h);
        float cx = w * 0.5f;
        float radius = ringRadius * scale;
        float thick = ringThickness * scale;
        float depth = thick * 0.34f;

        for (int i = 0; i < SEGMENTS; i++) {
            float a1 = (i / (float) SEGMENTS) * TAU;
            float a2 = ((i + 1f) / SEGMENTS) * TAU;
            float world1 = normalize(a1 + towerRotation);
            float world2 = normalize(a2 + towerRotation);
            if (isInArc(world1, ring.gapCenter, ring.gapSize)
                    && isInArc(world2, ring.gapCenter, ring.gapSize)) {
                continue;
            }

            float z1 = (float) Math.cos(a1);
            float z2 = (float) Math.cos(a2);
            float x1 = cx + (float) Math.sin(a1) * radius + z1 * radius * 0.055f;
            float x2 = cx + (float) Math.sin(a2) * radius + z2 * radius * 0.055f;
            float y1 = ring.y - z1 * radius * 0.36f;
            float y2 = ring.y - z2 * radius * 0.36f;
            int color = isDanger(ring, world1, world2) ? DANGER_COLOR : ring.color;
            float segmentThickness = thick * 0.92f;

            paint.setColor(shade(color, 0.45f));
            drawSegment(canvas, x1, y1 + depth, x2, y2 + depth, segmentThickness);

            paint.setColor(shade(color, 0.92f + Math.max(0f, z1) * 0.28f));
            drawSegment(canvas, x1, y1, x2, y2, segmentThickness);

            if (z1 > 0.2f) {
                paint.setColor(withAlpha(Color.WHITE, (int) (56f * z1)));
                drawSegment(canvas, x1, y1 - thick * 0.18f, x2, y2 - thick * 0.18f, segmentThickness * 0.34f);
            }
        }
    }

    private void drawSegment(Canvas canvas, float x1, float y1, float x2, float y2, float thick) {
        path.reset();
        path.moveTo(x1 - thick * 0.5f, y1);
        path.lineTo(x2 - thick * 0.5f, y2);
        path.lineTo(x2 + thick * 0.5f, y2);
        path.lineTo(x1 + thick * 0.5f, y1);
        path.close();
        canvas.drawPath(path, paint);
    }

    private void drawBall(Canvas canvas, int w) {
        LevelConfig level = getCurrentLevel();
        float x = w * 0.5f;
        paint.setColor(withAlpha(level.ballOuter, 62));
        canvas.drawCircle(x, ballY + ballRadius * 0.32f, ballRadius * 1.8f, paint);

        paint.setShader(new RadialGradient(
                x - ballRadius * 0.34f,
                ballY - ballRadius * 0.44f,
                ballRadius * 1.45f,
                level.ballInner,
                level.ballOuter,
                Shader.TileMode.CLAMP));
        canvas.drawCircle(x, ballY, ballRadius, paint);
        paint.setShader(null);
    }

    private void drawSparks(Canvas canvas) {
        for (Spark spark : sparks) {
            float t = Math.max(0f, spark.life / spark.maxLife);
            paint.setColor(withAlpha(spark.color, (int) (230f * t)));
            canvas.drawCircle(spark.x, spark.y, 3f + 8f * t, paint);
        }
    }

    private void drawHud(Canvas canvas, int w, int h) {
        float pillHeight = h * 0.072f;
        float top = h * 0.045f;
        float side = w * 0.055f;
        float gap = w * 0.026f;
        float leftWidth = w * 0.21f;
        float centerWidth = w * 0.29f;
        float menuWidth = w * 0.16f;
        float rightWidth = w * 0.14f;
        RectF left = new RectF(side, top, side + leftWidth, top + pillHeight);
        RectF center = new RectF(left.right + gap, top, left.right + gap + centerWidth, top + pillHeight);
        hudMenuRect.set(center.right + gap, top, center.right + gap + menuWidth, top + pillHeight);
        RectF right = new RectF(w - side - rightWidth, top, w - side, top + pillHeight);

        drawGlassPanel(canvas, left, withAlpha(Color.WHITE, 18), withAlpha(getCurrentLevel().accentColor, 54));
        drawGlassPanel(canvas, center, withAlpha(Color.WHITE, 18), withAlpha(Color.WHITE, 34));
        drawGlassPanel(canvas, hudMenuRect, withAlpha(Color.WHITE, 18), withAlpha(getCurrentLevel().glowColorA, 72));
        drawGlassPanel(canvas, right, withAlpha(Color.WHITE, 18), withAlpha(Color.WHITE, 28));

        drawPillText(canvas, left, "LEVEL " + getCurrentLevel().levelNumber, 0.34f, w * 0.034f, withAlpha(Color.WHITE, 190));
        drawPillText(canvas, left, "Target " + getCurrentLevel().targetScore, 0.72f, w * 0.043f, Color.WHITE);

        drawPillText(canvas, center, "SCORE", 0.34f, w * 0.032f, withAlpha(Color.WHITE, 170));
        drawPillText(canvas, center, score + " / " + getCurrentLevel().targetScore, 0.72f, w * 0.052f, Color.WHITE);

        drawPillText(canvas, right, "BEST", 0.34f, w * 0.03f, withAlpha(Color.WHITE, 170));
        drawPillText(canvas, right, String.valueOf(best), 0.72f, w * 0.046f, Color.WHITE);

        drawCenteredText(canvas, "LEVELS", hudMenuRect.centerX(), hudMenuRect.centerY(), w * 0.032f, withAlpha(Color.WHITE, 240));
    }

    private void drawLevelSelect(Canvas canvas, int w, int h) {
        float cardWidth = w * 0.82f;
        float cardHeight = h * 0.7f;
        float left = (w - cardWidth) * 0.5f;
        float top = h * 0.14f;
        RectF card = new RectF(left, top, left + cardWidth, top + cardHeight);
        drawGlassPanel(canvas, card, withAlpha(Color.rgb(12, 16, 36), 228), withAlpha(getCurrentLevel().accentColor, 92));

        drawCenteredText(canvas, "NEON HELIX", card.centerX(), top + cardHeight * 0.12f, w * 0.09f, Color.WHITE);
        drawCenteredText(canvas, "Select a level and chase the target score", card.centerX(), top + cardHeight * 0.19f,
                w * 0.034f, withAlpha(Color.WHITE, 188));

        RectF bestPill = new RectF(card.left + cardWidth * 0.16f, top + cardHeight * 0.23f,
                card.right - cardWidth * 0.16f, top + cardHeight * 0.31f);
        drawGlassPanel(canvas, bestPill, withAlpha(Color.WHITE, 14), withAlpha(Color.WHITE, 26));
        drawCenteredText(canvas, "BEST SCORE  " + best, bestPill.centerX(), bestPill.centerY(), w * 0.038f, Color.WHITE);

        float buttonWidth = cardWidth * 0.7f;
        float buttonHeight = h * 0.08f;
        float startY = top + cardHeight * 0.37f;
        float spacing = h * 0.016f;
        int highlightedLevel = highestUnlockedLevel - 1;

        for (int i = 0; i < LEVELS.length; i++) {
            float buttonLeft = card.centerX() - buttonWidth * 0.5f;
            float buttonTop = startY + i * (buttonHeight + spacing);
            RectF rect = levelButtonRects[i];
            rect.set(buttonLeft, buttonTop, buttonLeft + buttonWidth, buttonTop + buttonHeight);
            boolean unlocked = i < highestUnlockedLevel;
            boolean selected = i == selectedLevelIndex;
            int fill = unlocked ? withAlpha(LEVELS[i].accentColor, selected ? 108 : 62) : withAlpha(Color.WHITE, 16);
            int stroke = unlocked ? withAlpha(LEVELS[i].glowColorA, selected ? 190 : 124) : withAlpha(Color.WHITE, 28);
            drawGlassPanel(canvas, rect, fill, stroke);
            if (selected || i == highlightedLevel) {
                paint.setColor(withAlpha(Color.WHITE, selected ? 48 : 24));
                canvas.drawRoundRect(new RectF(rect.left + 5f, rect.top + 5f, rect.right - 5f, rect.bottom - 5f),
                        rect.height() * 0.42f, rect.height() * 0.42f, paint);
            }
            drawAlignedText(canvas, "LEVEL " + LEVELS[i].levelNumber, rect.left + rect.width() * 0.16f,
                    rect.centerY() - rect.height() * 0.12f, w * 0.043f, Color.WHITE, Paint.Align.LEFT);
            String status = unlocked ? LEVELS[i].targetScore + " pts target" : "Locked";
            int statusColor = unlocked ? withAlpha(Color.WHITE, 188) : withAlpha(Color.WHITE, 112);
            drawAlignedText(canvas, status, rect.right - rect.width() * 0.08f,
                    rect.centerY() + rect.height() * 0.15f, w * 0.03f, statusColor, Paint.Align.RIGHT);
        }

        drawCenteredText(canvas, "Unlocked levels stay available after you clear them", card.centerX(),
                top + cardHeight * 0.95f, w * 0.028f, withAlpha(Color.WHITE, 138));
    }

    private void drawOverlay(Canvas canvas, int w, int h) {
        if (state == PLAYING) {
            return;
        }

        paint.setColor(Color.argb(152, 6, 8, 18));
        canvas.drawRect(0, 0, w, h, paint);

        float cardWidth = w * 0.78f;
        float cardHeight = h * 0.34f;
        float left = (w - cardWidth) * 0.5f;
        float top = h * 0.3f;
        RectF card = new RectF(left, top, left + cardWidth, top + cardHeight);
        drawGlassPanel(canvas, card, withAlpha(Color.rgb(10, 13, 30), 236), withAlpha(getCurrentLevel().accentColor, 110));

        String title;
        String subtitle;
        String hint;
        String primaryLabel;
        String secondaryLabel = "LEVELS";
        int titleColor;

        if (state == READY) {
            title = "LEVEL " + getCurrentLevel().levelNumber;
            subtitle = "Reach " + getCurrentLevel().targetScore + " points to clear this run";
            hint = "Drag left or right to rotate the tower";
            primaryLabel = "START";
            titleColor = Color.WHITE;
        } else if (state == LEVEL_COMPLETE) {
            title = getCurrentLevel().levelNumber == LEVELS.length ? "ALL LEVELS CLEAR" : "LEVEL COMPLETE";
            subtitle = "You hit " + score + " / " + getCurrentLevel().targetScore + " points";
            hint = getCurrentLevel().levelNumber == LEVELS.length ? "Replay the finale or jump back to level select"
                    : "Next level is now unlocked";
            primaryLabel = getCurrentLevel().levelNumber == LEVELS.length ? "REPLAY" : "NEXT";
            titleColor = Color.rgb(255, 235, 140);
        } else {
            title = "GAME OVER";
            subtitle = "Score " + score + " / " + getCurrentLevel().targetScore;
            hint = "Replay this level or switch to another unlocked stage";
            primaryLabel = "REPLAY";
            titleColor = Color.rgb(255, 120, 164);
        }

        drawCenteredText(canvas, title, card.centerX(), top + cardHeight * 0.23f, w * 0.073f, titleColor);
        drawCenteredText(canvas, subtitle, card.centerX(), top + cardHeight * 0.4f, w * 0.036f, withAlpha(Color.WHITE, 210));
        drawCenteredText(canvas, hint, card.centerX(), top + cardHeight * 0.52f, w * 0.031f, withAlpha(Color.WHITE, 164));

        float buttonHeight = cardHeight * 0.18f;
        float buttonWidth = cardWidth * 0.34f;
        float buttonTop = top + cardHeight * 0.68f;
        primaryButtonRect.set(card.centerX() - buttonWidth - cardWidth * 0.04f, buttonTop,
                card.centerX() - cardWidth * 0.02f, buttonTop + buttonHeight);
        secondaryButtonRect.set(card.centerX() + cardWidth * 0.02f, buttonTop,
                card.centerX() + buttonWidth + cardWidth * 0.04f, buttonTop + buttonHeight);

        drawButton(canvas, primaryButtonRect, primaryLabel, withAlpha(getCurrentLevel().accentColor, 192), Color.WHITE);
        drawButton(canvas, secondaryButtonRect, secondaryLabel, withAlpha(Color.WHITE, 28), withAlpha(Color.WHITE, 230));
    }

    private void drawButton(Canvas canvas, RectF rect, String label, int fillColor, int textColor) {
        drawGlassPanel(canvas, rect, fillColor, withAlpha(Color.WHITE, 86));
        drawCenteredText(canvas, label, rect.centerX(), rect.centerY(), getWidth() * 0.034f, textColor);
    }

    private void drawGlassPanel(Canvas canvas, RectF rect, int fillColor, int strokeColor) {
        float radius = rect.height() * 0.42f;
        paint.setShader(new LinearGradient(rect.left, rect.top, rect.right, rect.bottom,
                brighten(fillColor, 1.05f), shade(fillColor, 0.86f), Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rect, radius, radius, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2f, rect.height() * 0.045f));
        paint.setColor(strokeColor);
        canvas.drawRoundRect(rect, radius, radius, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawPillText(Canvas canvas, RectF rect, String text, float verticalRatio, float size, int color) {
        drawCenteredText(canvas, text, rect.centerX(), rect.top + rect.height() * verticalRatio, size, color);
    }

    private void drawCenteredText(Canvas canvas, String text, float cx, float cy, float size, int color) {
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(size);
        textPaint.setColor(color);
        textPaint.setShadowLayer(size * 0.18f, 0f, 0f, withAlpha(color, 150));
        float baseline = cy - (textPaint.descent() + textPaint.ascent()) * 0.5f;
        canvas.drawText(text, cx, baseline, textPaint);
        textPaint.clearShadowLayer();
    }

    private void drawAlignedText(Canvas canvas, String text, float x, float y, float size, int color, Paint.Align align) {
        textPaint.setTextAlign(align);
        textPaint.setTextSize(size);
        textPaint.setColor(color);
        float baseline = y - (textPaint.descent() + textPaint.ascent()) * 0.5f;
        canvas.drawText(text, x, baseline, textPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX();
        float y = event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (state == LEVEL_SELECT) {
                    return true;
                }
                if (state == READY || state == GAME_OVER || state == LEVEL_COMPLETE) {
                    return true;
                }
                if (hudMenuRect.contains(x, y)) {
                    pressingMenuButton = true;
                    dragging = false;
                    return true;
                }
                dragging = state == PLAYING;
                lastTouchX = x;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging && state == PLAYING) {
                    float delta = (x - lastTouchX) * 0.014f;
                    towerRotation += delta;
                    spinVelocity = delta * 70f;
                    lastTouchX = x;
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (state == LEVEL_SELECT) {
                    handleLevelSelection(x, y);
                    return true;
                }
                if (state == READY) {
                    if (primaryButtonRect.contains(x, y)) {
                        state = PLAYING;
                        lastFrameNanos = System.nanoTime();
                    } else if (secondaryButtonRect.contains(x, y)) {
                        returnToLevelSelect();
                    }
                    return true;
                }
                if (state == GAME_OVER) {
                    if (primaryButtonRect.contains(x, y)) {
                        restartSelectedLevel();
                    } else if (secondaryButtonRect.contains(x, y)) {
                        returnToLevelSelect();
                    }
                    return true;
                }
                if (state == LEVEL_COMPLETE) {
                    if (primaryButtonRect.contains(x, y)) {
                        if (getCurrentLevel().levelNumber < LEVELS.length) {
                            openLevel(selectedLevelIndex + 1);
                        } else {
                            restartSelectedLevel();
                        }
                    } else if (secondaryButtonRect.contains(x, y)) {
                        returnToLevelSelect();
                    }
                    return true;
                }
                if (pressingMenuButton) {
                    pressingMenuButton = false;
                    dragging = false;
                    if (hudMenuRect.contains(x, y)) {
                        returnToLevelSelect();
                    }
                    return true;
                }
                dragging = false;
                return true;
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                pressingMenuButton = false;
                return true;
            default:
                return true;
        }
    }

    private void handleLevelSelection(float x, float y) {
        for (int i = 0; i < levelButtonRects.length; i++) {
            if (i < highestUnlockedLevel && levelButtonRects[i].contains(x, y)) {
                openLevel(i);
                return;
            }
        }
    }

    private void openLevel(int levelIndex) {
        selectedLevelIndex = clamp(levelIndex, 0, highestUnlockedLevel - 1);
        prefs.edit().putInt(KEY_LAST_LEVEL, selectedLevelIndex).apply();
        resetLevelScene();
        state = READY;
    }

    private void restartSelectedLevel() {
        resetLevelScene();
        state = READY;
    }

    private void returnToLevelSelect() {
        dragging = false;
        pressingMenuButton = false;
        resetLevelScene();
        state = LEVEL_SELECT;
    }

    private boolean isDanger(Ring ring, float a1, float a2) {
        return ring.dangerSize > 0f
                && (isInArc(a1, ring.dangerCenter, ring.dangerSize)
                || isInArc(a2, ring.dangerCenter, ring.dangerSize));
    }

    private boolean isInArc(float angle, float center, float size) {
        angle = normalize(angle);
        center = normalize(center);
        float start = normalize(center - size * 0.5f);
        float end = normalize(center + size * 0.5f);
        return start <= end ? angle >= start && angle <= end : angle >= start || angle <= end;
    }

    private float normalize(float angle) {
        angle %= TAU;
        return angle < 0f ? angle + TAU : angle;
    }

    private float perspective(float y, int h) {
        float t = (y - h * 0.12f) / (h * 0.88f);
        return Math.max(0.62f, Math.min(1.14f, 0.72f + t * 0.38f));
    }

    private float randomBetween(float min, float max) {
        return min + random.nextFloat() * (max - min);
    }

    private int shade(int color, float amount) {
        return Color.argb(Color.alpha(color),
                clamp((int) (Color.red(color) * amount)),
                clamp((int) (Color.green(color) * amount)),
                clamp((int) (Color.blue(color) * amount)));
    }

    private int brighten(int color, float amount) {
        return Color.argb(Color.alpha(color),
                clamp((int) (Color.red(color) * amount)),
                clamp((int) (Color.green(color) * amount)),
                clamp((int) (Color.blue(color) * amount)));
    }

    private int withAlpha(int color, int alpha) {
        return Color.argb(clamp(alpha), Color.red(color), Color.green(color), Color.blue(color));
    }

    private int clamp(int value) {
        return Math.max(0, Math.min(255, value));
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private LevelConfig getCurrentLevel() {
        return LEVELS[clamp(selectedLevelIndex, 0, LEVELS.length - 1)];
    }

    private static class LevelConfig {
        final int levelNumber;
        final int targetScore;
        final float gapSizeMin;
        final float gapSizeMax;
        final float dangerSizeMin;
        final float dangerSizeMax;
        final int[] palette;
        final int backgroundTop;
        final int backgroundBottom;
        final int glowColorA;
        final int glowColorB;
        final int poleLight;
        final int poleDark;
        final int ballInner;
        final int ballOuter;
        final int accentColor;

        LevelConfig(int levelNumber, int targetScore, float gapSizeMin, float gapSizeMax,
                    float dangerSizeMin, float dangerSizeMax, int[] palette,
                    int backgroundTop, int backgroundBottom, int glowColorA, int glowColorB,
                    int poleLight, int poleDark, int ballInner, int ballOuter, int accentColor) {
            this.levelNumber = levelNumber;
            this.targetScore = targetScore;
            this.gapSizeMin = gapSizeMin;
            this.gapSizeMax = gapSizeMax;
            this.dangerSizeMin = dangerSizeMin;
            this.dangerSizeMax = dangerSizeMax;
            this.palette = palette;
            this.backgroundTop = backgroundTop;
            this.backgroundBottom = backgroundBottom;
            this.glowColorA = glowColorA;
            this.glowColorB = glowColorB;
            this.poleLight = poleLight;
            this.poleDark = poleDark;
            this.ballInner = ballInner;
            this.ballOuter = ballOuter;
            this.accentColor = accentColor;
        }
    }

    private static class Ring {
        float y;
        float gapCenter;
        float gapSize;
        float dangerCenter;
        float dangerSize;
        int color;
    }

    private static class Spark {
        float x;
        float y;
        float vx;
        float vy;
        float life;
        float maxLife;
        int color;
    }
}

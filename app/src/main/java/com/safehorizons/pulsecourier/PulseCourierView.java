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
    private static final int READY = 0;
    private static final int PLAYING = 1;
    private static final int GAME_OVER = 2;
    private static final float TAU = (float) (Math.PI * 2.0);
    private static final int SEGMENTS = 96;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Random random = new Random();
    private final List<Ring> rings = new ArrayList<>();
    private final List<Spark> sparks = new ArrayList<>();
    private final SharedPreferences prefs;

    private int state = READY;
    private int score;
    private int best;
    private boolean running;
    private boolean dragging;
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
        prefs = context.getSharedPreferences("helix-simple", Context.MODE_PRIVATE);
        best = prefs.getInt("best", 0);
        textPaint.setColor(Color.WHITE);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(true);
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
        resetGame();
    }

    private void resetGame() {
        int w = Math.max(1, getWidth());
        int h = Math.max(1, getHeight());
        ballRadius = Math.max(22f, w * 0.055f);
        ringRadius = w * 0.34f;
        ringThickness = Math.max(34f, w * 0.095f);
        floorGap = h * 0.13f;
        ballY = h * 0.27f;
        ballVelocity = 0f;
        towerRotation = 0f;
        spinVelocity = 0f;
        score = 0;
        lastHitTime = 0L;
        sparks.clear();
        rings.clear();
        for (int i = 0; i < 18; i++) {
            Ring ring = createRing(i);
            ring.y = h * 0.43f + i * floorGap;
            rings.add(ring);
        }
    }

    private Ring createRing(int index) {
        Ring ring = new Ring();
        ring.gapCenter = random.nextFloat() * TAU;
        ring.gapSize = 1.05f + random.nextFloat() * 0.35f;
        ring.dangerCenter = normalize(ring.gapCenter + 1.8f + random.nextFloat() * 2.2f);
        ring.dangerSize = index < 2 ? 0f : 0.48f + random.nextFloat() * 0.22f;
        int[] colors = {
                Color.rgb(139, 214, 36),
                Color.rgb(80, 198, 230),
                Color.rgb(146, 224, 43),
                Color.rgb(63, 202, 151)
        };
        ring.color = colors[index % colors.length];
        return ring;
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
                burst(getWidth() * 0.5f, ring.y, Color.rgb(92, 82, 214), 24);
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
        while (rings.size() < 18) {
            Ring last = rings.get(rings.size() - 1);
            Ring next = createRing(score + rings.size());
            next.y = last.y + floorGap;
            rings.add(next);
        }
    }

    private void updateMetrics() {
        int w = Math.max(1, getWidth());
        int h = Math.max(1, getHeight());
        ballRadius = Math.max(22f, w * 0.055f);
        ringRadius = w * 0.34f;
        ringThickness = Math.max(34f, w * 0.095f);
        floorGap = h * 0.13f;
    }

    private void lose() {
        state = GAME_OVER;
        ballVelocity = -250f;
        burst(getWidth() * 0.5f, ballY, Color.rgb(114, 77, 205), 42);
        if (score > best) {
            best = score;
            prefs.edit().putInt("best", best).apply();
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
        drawHud(canvas, w, h);
    }

    private void drawBackground(Canvas canvas, int w, int h) {
        paint.setShader(new LinearGradient(0, 0, w, h,
                Color.rgb(230, 247, 235),
                Color.rgb(194, 223, 205),
                Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
        paint.setColor(Color.argb(45, 255, 255, 255));
        for (int i = 0; i < 18; i++) {
            float x = (i * 73) % Math.max(1, w);
            float y = (i * 137 + score * 9) % Math.max(1, h);
            canvas.drawCircle(x, y, 4f + i % 3, paint);
        }
    }

    private void drawTower(Canvas canvas, int w, int h) {
        float cx = w * 0.5f;
        paint.setShader(new LinearGradient(cx - 24f, 0, cx + 24f, 0,
                Color.WHITE,
                Color.rgb(208, 242, 222),
                Shader.TileMode.CLAMP));
        RectF pole = new RectF(cx - w * 0.045f, -h, cx + w * 0.045f, h * 2f);
        canvas.drawRoundRect(pole, w * 0.04f, w * 0.04f, paint);
        paint.setShader(null);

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
            int color = isDanger(ring, world1, world2) ? Color.rgb(238, 57, 80) : ring.color;
            float segmentThickness = thick * 0.92f;

            paint.setColor(darker(color, 0.58f));
            drawSegment(canvas, x1, y1 + depth, x2, y2 + depth, segmentThickness);

            paint.setColor(shade(color, 0.80f + Math.max(0f, z1) * 0.22f));
            drawSegment(canvas, x1, y1, x2, y2, segmentThickness);

            if (z1 > 0.25f) {
                paint.setColor(Color.argb((int) (45f * z1), 255, 255, 255));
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
        float x = w * 0.5f;
        paint.setColor(Color.argb(55, 90, 66, 180));
        canvas.drawCircle(x, ballY + ballRadius * 0.3f, ballRadius * 1.75f, paint);
        paint.setShader(new RadialGradient(
                x - ballRadius * 0.35f,
                ballY - ballRadius * 0.45f,
                ballRadius * 1.4f,
                Color.WHITE,
                Color.rgb(92, 75, 213),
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
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTextSize(w * 0.105f);
        textPaint.setColor(Color.WHITE);
        canvas.drawText(String.valueOf(score), w * 0.07f, h * 0.09f, textPaint);

        textPaint.setTextAlign(Paint.Align.RIGHT);
        textPaint.setTextSize(w * 0.04f);
        textPaint.setColor(Color.argb(220, 255, 255, 255));
        canvas.drawText("BEST " + best, w * 0.93f, h * 0.065f, textPaint);

        if (state == READY || state == GAME_OVER) {
            paint.setColor(Color.argb(145, 22, 27, 35));
            canvas.drawRect(0, 0, w, h, paint);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setColor(Color.WHITE);
            textPaint.setTextSize(w * 0.095f);
            canvas.drawText("HELIX JUMP", w * 0.5f, h * 0.36f, textPaint);
            textPaint.setTextSize(w * 0.052f);
            textPaint.setColor(state == GAME_OVER ? Color.rgb(255, 210, 80) : Color.WHITE);
            canvas.drawText(state == GAME_OVER ? "GAME OVER" : "DRAG TO ROTATE", w * 0.5f, h * 0.43f, textPaint);
            textPaint.setTextSize(w * 0.044f);
            textPaint.setColor(Color.argb(235, 255, 255, 255));
            canvas.drawText(state == GAME_OVER ? "TAP TO PLAY AGAIN" : "TAP TO START", w * 0.5f, h * 0.72f, textPaint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                dragging = true;
                lastTouchX = event.getX();
                if (state == READY || state == GAME_OVER) {
                    resetGame();
                    state = PLAYING;
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging && state == PLAYING) {
                    float x = event.getX();
                    float delta = (x - lastTouchX) * 0.014f;
                    towerRotation += delta;
                    spinVelocity = delta * 70f;
                    lastTouchX = x;
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                return true;
            default:
                return true;
        }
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

    private int shade(int color, float amount) {
        return Color.rgb(
                clamp((int) (Color.red(color) * amount)),
                clamp((int) (Color.green(color) * amount)),
                clamp((int) (Color.blue(color) * amount)));
    }

    private int darker(int color, float amount) {
        return shade(color, amount);
    }

    private int withAlpha(int color, int alpha) {
        return Color.argb(clamp(alpha), Color.red(color), Color.green(color), Color.blue(color));
    }

    private int clamp(int value) {
        return Math.max(0, Math.min(255, value));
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

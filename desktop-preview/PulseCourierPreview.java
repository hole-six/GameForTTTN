import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.prefs.Preferences;

public class PulseCourierPreview {
    public static void main(String[] args) {
        JFrame frame = new JFrame("Neon Helix - Preview");
        GamePanel panel = new GamePanel();
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setContentPane(panel);
        frame.setSize(430, 760);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        panel.start();
    }

    static class GamePanel extends JPanel {
        static final int LEVEL_SELECT = 0;
        static final int READY = 1;
        static final int PLAYING = 2;
        static final int LEVEL_COMPLETE = 3;
        static final int GAME_OVER = 4;
        static final float TAU = (float) (Math.PI * 2.0);
        static final int SEGMENTS = 96;
        static final int RING_POOL_SIZE = 18;
        static final Color DANGER_COLOR = new Color(255, 72, 140);

        static final LevelConfig[] LEVELS = new LevelConfig[]{
                new LevelConfig(1, 10, 1.26f, 1.42f, 0.36f, 0.48f,
                        new Color[]{new Color(64, 242, 214), new Color(86, 170, 255), new Color(120, 246, 162), new Color(255, 111, 214)},
                        new Color(6, 11, 34), new Color(21, 31, 68), new Color(0, 194, 255), new Color(173, 93, 255),
                        new Color(211, 235, 255), new Color(61, 95, 150), Color.WHITE, new Color(96, 113, 255), new Color(72, 243, 210)),
                new LevelConfig(2, 20, 1.16f, 1.32f, 0.42f, 0.56f,
                        new Color[]{new Color(60, 232, 244), new Color(255, 126, 247), new Color(255, 176, 84), new Color(88, 247, 176)},
                        new Color(9, 8, 40), new Color(31, 20, 80), new Color(255, 106, 214), new Color(69, 212, 255),
                        new Color(230, 240, 255), new Color(70, 80, 156), new Color(255, 250, 255), new Color(255, 110, 224), new Color(255, 148, 226)),
                new LevelConfig(3, 30, 1.06f, 1.24f, 0.48f, 0.62f,
                        new Color[]{new Color(255, 120, 215), new Color(84, 198, 255), new Color(255, 160, 76), new Color(76, 255, 195)},
                        new Color(18, 8, 38), new Color(44, 14, 76), new Color(255, 111, 120), new Color(0, 223, 255),
                        new Color(240, 230, 255), new Color(86, 74, 154), Color.WHITE, new Color(255, 133, 88), new Color(255, 149, 109)),
                new LevelConfig(4, 45, 0.98f, 1.16f, 0.54f, 0.68f,
                        new Color[]{new Color(255, 152, 71), new Color(255, 89, 182), new Color(88, 223, 255), new Color(134, 255, 116)},
                        new Color(20, 11, 25), new Color(59, 24, 65), new Color(255, 126, 90), new Color(255, 73, 149),
                        new Color(255, 241, 230), new Color(130, 75, 110), Color.WHITE, new Color(255, 165, 92), new Color(255, 179, 118)),
                new LevelConfig(5, 60, 0.92f, 1.08f, 0.60f, 0.74f,
                        new Color[]{new Color(88, 240, 255), new Color(255, 91, 153), new Color(255, 184, 72), new Color(142, 102, 255)},
                        new Color(5, 7, 26), new Color(27, 8, 54), new Color(255, 114, 190), new Color(47, 213, 255),
                        new Color(226, 238, 255), new Color(62, 70, 140), Color.WHITE, new Color(100, 214, 255), new Color(101, 232, 255))
        };

        final Random random = new Random();
        final List<Ring> rings = new ArrayList<>();
        final List<Spark> sparks = new ArrayList<>();
        final Timer timer = new Timer(16, e -> tick());
        final Preferences prefs = Preferences.userRoot().node("helix-simple-preview");
        final Rectangle2D.Float[] levelButtonRects = new Rectangle2D.Float[LEVELS.length];
        final Rectangle2D.Float primaryButtonRect = new Rectangle2D.Float();
        final Rectangle2D.Float secondaryButtonRect = new Rectangle2D.Float();
        final Rectangle2D.Float hudMenuRect = new Rectangle2D.Float();

        int state = LEVEL_SELECT;
        int score;
        int best;
        int highestUnlockedLevel;
        int selectedLevelIndex;
        float towerRotation;
        float spinVelocity;
        float ballY;
        float ballVelocity;
        float ballRadius;
        float ringRadius;
        float ringThickness;
        float floorGap;
        boolean dragging;
        boolean pressingMenuButton;
        int lastMouseX;
        long lastNanos;
        long lastHitTime;

        GamePanel() {
            setBackground(Color.BLACK);
            best = prefs.getInt("best", 0);
            highestUnlockedLevel = Math.max(1, Math.min(LEVELS.length, prefs.getInt("highest_unlocked_level", 1)));
            selectedLevelIndex = clamp(prefs.getInt("last_selected_level", highestUnlockedLevel - 1), 0, highestUnlockedLevel - 1);
            for (int i = 0; i < levelButtonRects.length; i++) {
                levelButtonRects[i] = new Rectangle2D.Float();
            }

            addComponentListener(new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent e) {
                    updateMetrics();
                    resetLevelScene();
                    if (state != LEVEL_SELECT) {
                        state = READY;
                    }
                    repaint();
                }
            });

            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    if (state == LEVEL_SELECT || state == READY || state == GAME_OVER || state == LEVEL_COMPLETE) {
                        return;
                    }
                    if (hudMenuRect.contains(e.getPoint())) {
                        pressingMenuButton = true;
                        dragging = false;
                        return;
                    }
                    dragging = state == PLAYING;
                    lastMouseX = e.getX();
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    if (dragging && state == PLAYING) {
                        float delta = (e.getX() - lastMouseX) * 0.014f;
                        towerRotation += delta;
                        spinVelocity = delta * 70f;
                        lastMouseX = e.getX();
                    }
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    handleRelease(e.getX(), e.getY());
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
        }

        void start() {
            updateMetrics();
            resetLevelScene();
            lastNanos = System.nanoTime();
            timer.start();
        }

        void tick() {
            long now = System.nanoTime();
            float dt = Math.min(0.033f, (now - lastNanos) / 1_000_000_000f);
            lastNanos = now;
            update(dt);
            repaint();
        }

        void update(float dt) {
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

        void updateMetrics() {
            int w = Math.max(1, getWidth());
            int h = Math.max(1, getHeight());
            ballRadius = Math.max(22f, w * 0.055f);
            ringRadius = w * 0.34f;
            ringThickness = Math.max(34f, w * 0.095f);
            floorGap = h * 0.13f;
        }

        void resetLevelScene() {
            int h = Math.max(1, getHeight());
            ballY = h * 0.27f;
            ballVelocity = 0f;
            towerRotation = 0f;
            spinVelocity = 0f;
            score = 0;
            lastHitTime = 0L;
            rings.clear();
            sparks.clear();
            for (int i = 0; i < RING_POOL_SIZE; i++) {
                Ring ring = createRing(i);
                ring.y = h * 0.43f + i * floorGap;
                rings.add(ring);
            }
        }

        void replenishRings() {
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

        Ring createRing(int index) {
            LevelConfig level = getCurrentLevel();
            Ring ring = new Ring();
            ring.gapCenter = random.nextFloat() * TAU;
            ring.gapSize = randomBetween(level.gapSizeMin, level.gapSizeMax);
            ring.dangerCenter = normalize(ring.gapCenter + 1.55f + random.nextFloat() * 2.35f);
            ring.dangerSize = index < 2 ? 0f : randomBetween(level.dangerSizeMin, level.dangerSizeMax);
            ring.color = level.palette[index % level.palette.length];
            return ring;
        }

        void completeLevel() {
            state = LEVEL_COMPLETE;
            ballVelocity = 0f;
            spinVelocity *= 0.35f;
            burst(getWidth() * 0.5f, ballY, Color.WHITE, 14);
            int unlocked = Math.min(LEVELS.length, Math.max(highestUnlockedLevel, getCurrentLevel().levelNumber + 1));
            if (unlocked != highestUnlockedLevel) {
                highestUnlockedLevel = unlocked;
                prefs.putInt("highest_unlocked_level", highestUnlockedLevel);
            }
        }

        void lose() {
            state = GAME_OVER;
            dragging = false;
            pressingMenuButton = false;
            ballVelocity = -250f;
            burst(getWidth() * 0.5f, ballY, DANGER_COLOR, 42);
            updateBestIfNeeded();
        }

        void updateBestIfNeeded() {
            if (score > best) {
                best = score;
                prefs.putInt("best", best);
            }
        }

        void updateSparks(float dt) {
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

        void burst(float x, float y, Color color, int count) {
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
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            drawBackground(g, w, h);
            drawTower(g, w, h);
            drawBall(g, w);
            drawSparks(g);
            if (state != LEVEL_SELECT) {
                drawHud(g, w, h);
            }
            if (state == LEVEL_SELECT) {
                drawLevelSelect(g, w, h);
            } else {
                drawOverlay(g, w, h);
            }
            g.dispose();
        }

        void drawBackground(Graphics2D g, int w, int h) {
            LevelConfig level = getCurrentLevel();
            g.setPaint(new GradientPaint(0, 0, level.backgroundTop, w, h, level.backgroundBottom));
            g.fillRect(0, 0, w, h);

            drawGlow(g, w * 0.22f, h * 0.2f, w * 0.5f, withAlpha(level.glowColorA, 180));
            drawGlow(g, w * 0.78f, h * 0.32f, w * 0.42f, withAlpha(level.glowColorB, 160));

            for (int i = 0; i < 20; i++) {
                float x = ((i * 91f) + score * 16f) % Math.max(1, w);
                float y = ((i * 137f) + score * 11f) % Math.max(1, h);
                float radius = 2.8f + (i % 4) * 1.5f;
                g.setColor(withAlpha(level.accentColor, 46 + (i % 5) * 12));
                g.fill(new Ellipse2D.Float(x - radius, y - radius, radius * 2f, radius * 2f));
            }
        }

        void drawGlow(Graphics2D g, float cx, float cy, float radius, Color color) {
            RadialGradientPaint paint = new RadialGradientPaint(cx, cy, radius,
                    new float[]{0f, 1f},
                    new Color[]{color, withAlpha(color, 0)});
            g.setPaint(paint);
            g.fill(new Ellipse2D.Float(cx - radius, cy - radius, radius * 2f, radius * 2f));
        }

        void drawTower(Graphics2D g, int w, int h) {
            float cx = w * 0.5f;
            LevelConfig level = getCurrentLevel();
            g.setPaint(new GradientPaint(cx - 24f, 0, level.poleLight, cx + 24f, 0, level.poleDark));
            g.fill(new RoundRectangle2D.Float(cx - w * 0.045f, -h, w * 0.09f, h * 3f, w * 0.04f, w * 0.04f));

            g.setColor(withAlpha(Color.WHITE, 48));
            g.fill(new RoundRectangle2D.Float(cx - w * 0.015f, -h, w * 0.03f, h * 3f, w * 0.016f, w * 0.016f));

            for (Ring ring : rings) {
                if (ring.y > -floorGap && ring.y < h + floorGap) {
                    drawRing(g, ring, w, h);
                }
            }
        }

        void drawRing(Graphics2D g, Ring ring, int w, int h) {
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
                Color color = isDanger(ring, world1, world2) ? DANGER_COLOR : ring.color;
                float segmentThickness = thick * 0.92f;

                g.setColor(shade(color, 0.45f));
                drawSegment(g, x1, y1 + depth, x2, y2 + depth, segmentThickness);

                g.setColor(shade(color, 0.92f + Math.max(0f, z1) * 0.28f));
                drawSegment(g, x1, y1, x2, y2, segmentThickness);

                if (z1 > 0.2f) {
                    g.setColor(withAlpha(Color.WHITE, Math.min(255, (int) (56f * z1))));
                    drawSegment(g, x1, y1 - thick * 0.18f, x2, y2 - thick * 0.18f, segmentThickness * 0.34f);
                }
            }
        }

        void drawSegment(Graphics2D g, float x1, float y1, float x2, float y2, float thick) {
            Path2D.Float p = new Path2D.Float();
            p.moveTo(x1 - thick * 0.5f, y1);
            p.lineTo(x2 - thick * 0.5f, y2);
            p.lineTo(x2 + thick * 0.5f, y2);
            p.lineTo(x1 + thick * 0.5f, y1);
            p.closePath();
            g.fill(p);
        }

        void drawBall(Graphics2D g, int w) {
            LevelConfig level = getCurrentLevel();
            float x = w * 0.5f;
            g.setColor(withAlpha(level.ballOuter, 62));
            g.fill(new Ellipse2D.Float(x - ballRadius * 1.8f, ballY - ballRadius * 1.48f,
                    ballRadius * 3.6f, ballRadius * 3.6f));
            RadialGradientPaint paint = new RadialGradientPaint(
                    x - ballRadius * 0.34f, ballY - ballRadius * 0.44f, ballRadius * 1.45f,
                    new float[]{0f, 1f},
                    new Color[]{level.ballInner, level.ballOuter});
            g.setPaint(paint);
            g.fill(new Ellipse2D.Float(x - ballRadius, ballY - ballRadius, ballRadius * 2f, ballRadius * 2f));
        }

        void drawSparks(Graphics2D g) {
            for (Spark spark : sparks) {
                float t = Math.max(0f, spark.life / spark.maxLife);
                g.setColor(withAlpha(spark.color, (int) (230f * t)));
                float r = 3f + 8f * t;
                g.fill(new Ellipse2D.Float(spark.x - r, spark.y - r, r * 2f, r * 2f));
            }
        }

        void drawHud(Graphics2D g, int w, int h) {
            float pillHeight = h * 0.072f;
            float top = h * 0.045f;
            float side = w * 0.055f;
            float gap = w * 0.026f;
            float leftWidth = w * 0.21f;
            float centerWidth = w * 0.29f;
            float menuWidth = w * 0.16f;
            float rightWidth = w * 0.14f;
            Rectangle2D.Float left = new Rectangle2D.Float(side, top, leftWidth, pillHeight);
            Rectangle2D.Float center = new Rectangle2D.Float(left.x + left.width + gap, top, centerWidth, pillHeight);
            hudMenuRect.setRect(center.x + center.width + gap, top, menuWidth, pillHeight);
            Rectangle2D.Float right = new Rectangle2D.Float(w - side - rightWidth, top, rightWidth, pillHeight);

            drawGlassPanel(g, left, withAlpha(Color.WHITE, 18), withAlpha(getCurrentLevel().accentColor, 54));
            drawGlassPanel(g, center, withAlpha(Color.WHITE, 18), withAlpha(Color.WHITE, 34));
            drawGlassPanel(g, hudMenuRect, withAlpha(Color.WHITE, 18), withAlpha(getCurrentLevel().glowColorA, 72));
            drawGlassPanel(g, right, withAlpha(Color.WHITE, 18), withAlpha(Color.WHITE, 28));

            drawPillText(g, left, "LEVEL " + getCurrentLevel().levelNumber, 0.34f, Math.round(w * 0.034f), withAlpha(Color.WHITE, 190));
            drawPillText(g, left, "Target " + getCurrentLevel().targetScore, 0.72f, Math.round(w * 0.043f), Color.WHITE);

            drawPillText(g, center, "SCORE", 0.34f, Math.round(w * 0.032f), withAlpha(Color.WHITE, 170));
            drawPillText(g, center, score + " / " + getCurrentLevel().targetScore, 0.72f, Math.round(w * 0.052f), Color.WHITE);

            drawPillText(g, right, "BEST", 0.34f, Math.round(w * 0.03f), withAlpha(Color.WHITE, 170));
            drawPillText(g, right, String.valueOf(best), 0.72f, Math.round(w * 0.046f), Color.WHITE);

            drawCentered(g, "LEVELS", hudMenuRect.getCenterX(), hudMenuRect.getCenterY(), Math.round(w * 0.032f), withAlpha(Color.WHITE, 240));
        }

        void drawLevelSelect(Graphics2D g, int w, int h) {
            float cardWidth = w * 0.82f;
            float cardHeight = h * 0.7f;
            float left = (w - cardWidth) * 0.5f;
            float top = h * 0.14f;
            Rectangle2D.Float card = new Rectangle2D.Float(left, top, cardWidth, cardHeight);
            drawGlassPanel(g, card, withAlpha(new Color(12, 16, 36), 228), withAlpha(getCurrentLevel().accentColor, 92));

            drawCentered(g, "NEON HELIX", card.getCenterX(), top + cardHeight * 0.12f, Math.round(w * 0.09f), Color.WHITE);
            drawCentered(g, "Select a level and chase the target score", card.getCenterX(),
                    top + cardHeight * 0.19f, Math.round(w * 0.034f), withAlpha(Color.WHITE, 188));

            Rectangle2D.Float bestPill = new Rectangle2D.Float(card.x + card.width * 0.16f, top + cardHeight * 0.23f,
                    card.width * 0.68f, cardHeight * 0.08f);
            drawGlassPanel(g, bestPill, withAlpha(Color.WHITE, 14), withAlpha(Color.WHITE, 26));
            drawCentered(g, "BEST SCORE  " + best, bestPill.getCenterX(), bestPill.getCenterY(), Math.round(w * 0.038f), Color.WHITE);

            float buttonWidth = cardWidth * 0.7f;
            float buttonHeight = h * 0.08f;
            float startY = top + cardHeight * 0.37f;
            float spacing = h * 0.016f;
            int highlightedLevel = highestUnlockedLevel - 1;

            for (int i = 0; i < LEVELS.length; i++) {
                float buttonLeft = (float) (card.getCenterX() - buttonWidth * 0.5f);
                float buttonTop = startY + i * (buttonHeight + spacing);
                Rectangle2D.Float rect = levelButtonRects[i];
                rect.setRect(buttonLeft, buttonTop, buttonWidth, buttonHeight);
                boolean unlocked = i < highestUnlockedLevel;
                boolean selected = i == selectedLevelIndex;
                Color fill = unlocked ? withAlpha(LEVELS[i].accentColor, selected ? 108 : 62) : withAlpha(Color.WHITE, 16);
                Color stroke = unlocked ? withAlpha(LEVELS[i].glowColorA, selected ? 190 : 124) : withAlpha(Color.WHITE, 28);
                drawGlassPanel(g, rect, fill, stroke);
                if (selected || i == highlightedLevel) {
                    g.setColor(withAlpha(Color.WHITE, selected ? 48 : 24));
                    g.fill(new RoundRectangle2D.Float(rect.x + 5f, rect.y + 5f, rect.width - 10f, rect.height - 10f,
                            rect.height * 0.42f, rect.height * 0.42f));
                }
                drawAligned(g, "LEVEL " + LEVELS[i].levelNumber, rect.x + rect.width * 0.16f,
                        rect.y + rect.height * 0.42f, Math.round(w * 0.043f), Color.WHITE, true);
                String status = unlocked ? LEVELS[i].targetScore + " pts target" : "Locked";
                Color statusColor = unlocked ? withAlpha(Color.WHITE, 188) : withAlpha(Color.WHITE, 112);
                drawAlignedRight(g, status, rect.x + rect.width * 0.92f, rect.y + rect.height * 0.58f,
                        Math.round(w * 0.03f), statusColor);
            }

            drawCentered(g, "Unlocked levels stay available after you clear them",
                    card.getCenterX(), top + cardHeight * 0.95f, Math.round(w * 0.028f), withAlpha(Color.WHITE, 138));
        }

        void drawOverlay(Graphics2D g, int w, int h) {
            if (state == PLAYING) {
                return;
            }

            g.setColor(new Color(6, 8, 18, 152));
            g.fillRect(0, 0, w, h);

            float cardWidth = w * 0.78f;
            float cardHeight = h * 0.34f;
            float left = (w - cardWidth) * 0.5f;
            float top = h * 0.3f;
            Rectangle2D.Float card = new Rectangle2D.Float(left, top, cardWidth, cardHeight);
            drawGlassPanel(g, card, withAlpha(new Color(10, 13, 30), 236), withAlpha(getCurrentLevel().accentColor, 110));

            String title;
            String subtitle;
            String hint;
            String primaryLabel;
            String secondaryLabel = "LEVELS";
            Color titleColor;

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
                titleColor = new Color(255, 235, 140);
            } else {
                title = "GAME OVER";
                subtitle = "Score " + score + " / " + getCurrentLevel().targetScore;
                hint = "Replay this level or switch to another unlocked stage";
                primaryLabel = "REPLAY";
                titleColor = new Color(255, 120, 164);
            }

            drawCentered(g, title, card.getCenterX(), top + cardHeight * 0.23f, Math.round(w * 0.073f), titleColor);
            drawCentered(g, subtitle, card.getCenterX(), top + cardHeight * 0.4f, Math.round(w * 0.036f), withAlpha(Color.WHITE, 210));
            drawCentered(g, hint, card.getCenterX(), top + cardHeight * 0.52f, Math.round(w * 0.031f), withAlpha(Color.WHITE, 164));

            float buttonHeight = cardHeight * 0.18f;
            float buttonWidth = cardWidth * 0.34f;
            float buttonTop = top + cardHeight * 0.68f;
            primaryButtonRect.setRect(card.getCenterX() - buttonWidth - cardWidth * 0.04f, buttonTop, buttonWidth, buttonHeight);
            secondaryButtonRect.setRect(card.getCenterX() + cardWidth * 0.02f, buttonTop, buttonWidth, buttonHeight);

            drawButton(g, primaryButtonRect, primaryLabel, withAlpha(getCurrentLevel().accentColor, 192), Color.WHITE, w);
            drawButton(g, secondaryButtonRect, secondaryLabel, withAlpha(Color.WHITE, 28), withAlpha(Color.WHITE, 230), w);
        }

        void drawButton(Graphics2D g, Rectangle2D.Float rect, String label, Color fillColor, Color textColor, int w) {
            drawGlassPanel(g, rect, fillColor, withAlpha(Color.WHITE, 86));
            drawCentered(g, label, rect.getCenterX(), rect.getCenterY(), Math.round(w * 0.034f), textColor);
        }

        void drawGlassPanel(Graphics2D g, Rectangle2D.Float rect, Color fillColor, Color strokeColor) {
            float radius = rect.height * 0.42f;
            g.setPaint(new GradientPaint(rect.x, rect.y, brighten(fillColor, 1.05f),
                    rect.x + rect.width, rect.y + rect.height, shade(fillColor, 0.86f)));
            g.fill(new RoundRectangle2D.Float(rect.x, rect.y, rect.width, rect.height, radius, radius));
            g.setColor(strokeColor);
            g.draw(new RoundRectangle2D.Float(rect.x, rect.y, rect.width, rect.height, radius, radius));
        }

        void drawPillText(Graphics2D g, Rectangle2D.Float rect, String text, float verticalRatio, int size, Color color) {
            drawCentered(g, text, rect.getCenterX(), rect.y + rect.height * verticalRatio, size, color);
        }

        void drawCentered(Graphics2D g, String text, double x, double y, int size, Color color) {
            g.setFont(new Font("SansSerif", Font.BOLD, size));
            g.setColor(color);
            FontMetrics metrics = g.getFontMetrics();
            int baseline = (int) Math.round(y + (metrics.getAscent() - metrics.getDescent()) * 0.5);
            g.drawString(text, (int) Math.round(x - metrics.stringWidth(text) * 0.5), baseline);
        }

        void drawAligned(Graphics2D g, String text, double x, double y, int size, Color color, boolean left) {
            g.setFont(new Font("SansSerif", Font.BOLD, size));
            g.setColor(color);
            FontMetrics metrics = g.getFontMetrics();
            int baseline = (int) Math.round(y + (metrics.getAscent() - metrics.getDescent()) * 0.5);
            int drawX = left ? (int) Math.round(x) : (int) Math.round(x - metrics.stringWidth(text));
            g.drawString(text, drawX, baseline);
        }

        void drawAlignedRight(Graphics2D g, String text, double x, double y, int size, Color color) {
            drawAligned(g, text, x, y, size, color, false);
        }

        void handleRelease(float x, float y) {
            if (state == LEVEL_SELECT) {
                handleLevelSelection(x, y);
                return;
            }
            if (state == READY) {
                if (primaryButtonRect.contains(x, y)) {
                    state = PLAYING;
                    lastNanos = System.nanoTime();
                } else if (secondaryButtonRect.contains(x, y)) {
                    returnToLevelSelect();
                }
                return;
            }
            if (state == GAME_OVER) {
                if (primaryButtonRect.contains(x, y)) {
                    restartSelectedLevel();
                } else if (secondaryButtonRect.contains(x, y)) {
                    returnToLevelSelect();
                }
                return;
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
                return;
            }
            if (pressingMenuButton) {
                pressingMenuButton = false;
                dragging = false;
                if (hudMenuRect.contains(x, y)) {
                    returnToLevelSelect();
                }
                return;
            }
            dragging = false;
        }

        void handleLevelSelection(float x, float y) {
            for (int i = 0; i < levelButtonRects.length; i++) {
                if (i < highestUnlockedLevel && levelButtonRects[i].contains(x, y)) {
                    openLevel(i);
                    return;
                }
            }
        }

        void openLevel(int levelIndex) {
            selectedLevelIndex = clamp(levelIndex, 0, highestUnlockedLevel - 1);
            prefs.putInt("last_selected_level", selectedLevelIndex);
            resetLevelScene();
            state = READY;
        }

        void restartSelectedLevel() {
            resetLevelScene();
            state = READY;
        }

        void returnToLevelSelect() {
            dragging = false;
            pressingMenuButton = false;
            resetLevelScene();
            state = LEVEL_SELECT;
        }

        boolean isDanger(Ring ring, float a1, float a2) {
            return ring.dangerSize > 0f
                    && (isInArc(a1, ring.dangerCenter, ring.dangerSize)
                    || isInArc(a2, ring.dangerCenter, ring.dangerSize));
        }

        boolean isInArc(float angle, float center, float size) {
            angle = normalize(angle);
            center = normalize(center);
            float start = normalize(center - size * 0.5f);
            float end = normalize(center + size * 0.5f);
            return start <= end ? angle >= start && angle <= end : angle >= start || angle <= end;
        }

        float normalize(float angle) {
            angle %= TAU;
            return angle < 0f ? angle + TAU : angle;
        }

        float perspective(float y, int h) {
            float t = (y - h * 0.12f) / (h * 0.88f);
            return Math.max(0.62f, Math.min(1.14f, 0.72f + t * 0.38f));
        }

        float randomBetween(float min, float max) {
            return min + random.nextFloat() * (max - min);
        }

        Color shade(Color color, float amount) {
            return new Color(
                    clamp((int) (color.getRed() * amount)),
                    clamp((int) (color.getGreen() * amount)),
                    clamp((int) (color.getBlue() * amount)),
                    color.getAlpha());
        }

        Color brighten(Color color, float amount) {
            return new Color(
                    clamp((int) (color.getRed() * amount)),
                    clamp((int) (color.getGreen() * amount)),
                    clamp((int) (color.getBlue() * amount)),
                    color.getAlpha());
        }

        Color withAlpha(Color color, int alpha) {
            return new Color(color.getRed(), color.getGreen(), color.getBlue(), clamp(alpha));
        }

        int clamp(int value) {
            return Math.max(0, Math.min(255, value));
        }

        int clamp(int value, int min, int max) {
            return Math.max(min, Math.min(max, value));
        }

        LevelConfig getCurrentLevel() {
            return LEVELS[clamp(selectedLevelIndex, 0, LEVELS.length - 1)];
        }
    }

    static class LevelConfig {
        final int levelNumber;
        final int targetScore;
        final float gapSizeMin;
        final float gapSizeMax;
        final float dangerSizeMin;
        final float dangerSizeMax;
        final Color[] palette;
        final Color backgroundTop;
        final Color backgroundBottom;
        final Color glowColorA;
        final Color glowColorB;
        final Color poleLight;
        final Color poleDark;
        final Color ballInner;
        final Color ballOuter;
        final Color accentColor;

        LevelConfig(int levelNumber, int targetScore, float gapSizeMin, float gapSizeMax,
                    float dangerSizeMin, float dangerSizeMax, Color[] palette,
                    Color backgroundTop, Color backgroundBottom, Color glowColorA, Color glowColorB,
                    Color poleLight, Color poleDark, Color ballInner, Color ballOuter, Color accentColor) {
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

    static class Ring {
        float y;
        float gapCenter;
        float gapSize;
        float dangerCenter;
        float dangerSize;
        Color color;
    }

    static class Spark {
        float x;
        float y;
        float vx;
        float vy;
        float life;
        float maxLife;
        Color color;
    }
}

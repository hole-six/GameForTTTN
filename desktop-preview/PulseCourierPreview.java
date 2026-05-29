import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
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
        JFrame frame = new JFrame("Helix Jump - Preview");
        GamePanel panel = new GamePanel();
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setContentPane(panel);
        frame.setSize(430, 760);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        panel.start();
    }

    static class GamePanel extends JPanel {
        static final int READY = 0;
        static final int PLAYING = 1;
        static final int GAME_OVER = 2;
        static final float TAU = (float) (Math.PI * 2.0);
        static final int SEGMENTS = 96;

        final Random random = new Random();
        final List<Ring> rings = new ArrayList<>();
        final List<Spark> sparks = new ArrayList<>();
        final Timer timer = new Timer(16, e -> tick());
        final Preferences prefs = Preferences.userRoot().node("helix-simple-preview");

        int state = READY;
        int score;
        int best;
        float towerRotation;
        float spinVelocity;
        float ballY;
        float ballVelocity;
        float ballRadius;
        float ringRadius;
        float ringThickness;
        float floorGap;
        boolean dragging;
        int lastMouseX;
        long lastNanos;
        long lastHitTime;

        GamePanel() {
            setBackground(Color.BLACK);
            best = prefs.getInt("best", 0);
            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    dragging = true;
                    lastMouseX = e.getX();
                    if (state == READY || state == GAME_OVER) {
                        resetGame();
                        state = PLAYING;
                    }
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    if (dragging && state == PLAYING) {
                        int x = e.getX();
                        float delta = (x - lastMouseX) * 0.014f;
                        towerRotation += delta;
                        spinVelocity = delta * 70f;
                        lastMouseX = x;
                    }
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    dragging = false;
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
        }

        void start() {
            resetGame();
            lastNanos = System.nanoTime();
            timer.start();
        }

        void resetGame() {
            updateMetrics();
            int h = Math.max(1, getHeight());
            ballY = h * 0.27f;
            ballVelocity = 0f;
            towerRotation = 0f;
            spinVelocity = 0f;
            score = 0;
            lastHitTime = 0L;
            rings.clear();
            sparks.clear();
            for (int i = 0; i < 18; i++) {
                Ring ring = createRing(i);
                ring.y = h * 0.43f + i * floorGap;
                rings.add(ring);
            }
        }

        Ring createRing(int index) {
            Ring ring = new Ring();
            ring.gapCenter = random.nextFloat() * TAU;
            ring.gapSize = 1.05f + random.nextFloat() * 0.35f;
            ring.dangerCenter = normalize(ring.gapCenter + 1.8f + random.nextFloat() * 2.2f);
            ring.dangerSize = index < 2 ? 0f : 0.48f + random.nextFloat() * 0.22f;
            Color[] colors = {
                    new Color(139, 214, 36),
                    new Color(80, 198, 230),
                    new Color(146, 224, 43),
                    new Color(63, 202, 151)
            };
            ring.color = colors[index % colors.length];
            return ring;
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
                    burst(getWidth() * 0.5f, ring.y, new Color(92, 82, 214), 24);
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

        void updateMetrics() {
            int w = Math.max(1, getWidth());
            int h = Math.max(1, getHeight());
            ballRadius = Math.max(22f, w * 0.055f);
            ringRadius = w * 0.34f;
            ringThickness = Math.max(34f, w * 0.095f);
            floorGap = h * 0.13f;
        }

        void lose() {
            state = GAME_OVER;
            ballVelocity = -250f;
            burst(getWidth() * 0.5f, ballY, new Color(114, 77, 205), 42);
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
            drawHud(g, w, h);
            g.dispose();
        }

        void drawBackground(Graphics2D g, int w, int h) {
            g.setPaint(new GradientPaint(0, 0, new Color(230, 247, 235), w, h, new Color(194, 223, 205)));
            g.fillRect(0, 0, w, h);
            g.setColor(new Color(255, 255, 255, 45));
            for (int i = 0; i < 18; i++) {
                float x = (i * 73) % Math.max(1, w);
                float y = (i * 137 + score * 9) % Math.max(1, h);
                g.fill(new Ellipse2D.Float(x - 4f, y - 4f, 8f + i % 3, 8f + i % 3));
            }
        }

        void drawTower(Graphics2D g, int w, int h) {
            float cx = w * 0.5f;
            g.setPaint(new GradientPaint(cx - 24f, 0, Color.WHITE, cx + 24f, 0, new Color(208, 242, 222)));
            g.fill(new RoundRectangle2D.Float(cx - w * 0.045f, -h, w * 0.09f, h * 3f, w * 0.04f, w * 0.04f));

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
                Color color = isDanger(ring, world1, world2) ? new Color(238, 57, 80) : ring.color;
                float segmentThickness = thick * 0.92f;

                g.setColor(shade(color, 0.58f));
                drawSegment(g, x1, y1 + depth, x2, y2 + depth, segmentThickness);
                g.setColor(shade(color, 0.80f + Math.max(0f, z1) * 0.22f));
                drawSegment(g, x1, y1, x2, y2, segmentThickness);

                if (z1 > 0.25f) {
                    g.setColor(new Color(255, 255, 255, Math.min(255, (int) (45f * z1))));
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
            float x = w * 0.5f;
            g.setColor(new Color(90, 66, 180, 55));
            g.fill(new Ellipse2D.Float(x - ballRadius * 1.75f, ballY - ballRadius * 1.45f,
                    ballRadius * 3.5f, ballRadius * 3.5f));
            g.setPaint(new GradientPaint(x - ballRadius, ballY - ballRadius, Color.WHITE,
                    x + ballRadius, ballY + ballRadius, new Color(92, 75, 213)));
            g.fill(new Ellipse2D.Float(x - ballRadius, ballY - ballRadius, ballRadius * 2f, ballRadius * 2f));
        }

        void drawSparks(Graphics2D g) {
            for (Spark spark : sparks) {
                float t = Math.max(0f, spark.life / spark.maxLife);
                g.setColor(new Color(spark.color.getRed(), spark.color.getGreen(), spark.color.getBlue(), (int) (230f * t)));
                float r = 3f + 8f * t;
                g.fill(new Ellipse2D.Float(spark.x - r, spark.y - r, r * 2f, r * 2f));
            }
        }

        void drawHud(Graphics2D g, int w, int h) {
            g.setFont(new Font("SansSerif", Font.BOLD, Math.round(w * 0.105f)));
            g.setColor(Color.WHITE);
            g.drawString(String.valueOf(score), Math.round(w * 0.07f), Math.round(h * 0.09f));

            g.setFont(new Font("SansSerif", Font.BOLD, Math.round(w * 0.04f)));
            drawRight(g, "BEST " + best, Math.round(w * 0.93f), Math.round(h * 0.065f), new Color(255, 255, 255, 220));

            if (state == READY || state == GAME_OVER) {
                g.setColor(new Color(22, 27, 35, 145));
                g.fillRect(0, 0, w, h);
                drawCenter(g, "HELIX JUMP", w / 2, Math.round(h * 0.36f), Math.round(w * 0.095f), Color.WHITE);
                drawCenter(g, state == GAME_OVER ? "GAME OVER" : "DRAG TO ROTATE",
                        w / 2, Math.round(h * 0.43f), Math.round(w * 0.052f),
                        state == GAME_OVER ? new Color(255, 210, 80) : Color.WHITE);
                drawCenter(g, state == GAME_OVER ? "TAP TO PLAY AGAIN" : "TAP TO START",
                        w / 2, Math.round(h * 0.72f), Math.round(w * 0.044f), new Color(255, 255, 255, 235));
            }
        }

        void drawCenter(Graphics2D g, String text, int x, int y, int size, Color color) {
            g.setFont(new Font("SansSerif", Font.BOLD, size));
            g.setColor(color);
            FontMetrics metrics = g.getFontMetrics();
            g.drawString(text, x - metrics.stringWidth(text) / 2, y);
        }

        void drawRight(Graphics2D g, String text, int x, int y, Color color) {
            g.setColor(color);
            FontMetrics metrics = g.getFontMetrics();
            g.drawString(text, x - metrics.stringWidth(text), y);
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

        Color shade(Color color, float amount) {
            return new Color(
                    clamp((int) (color.getRed() * amount)),
                    clamp((int) (color.getGreen() * amount)),
                    clamp((int) (color.getBlue() * amount)));
        }

        int clamp(int value) {
            return Math.max(0, Math.min(255, value));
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

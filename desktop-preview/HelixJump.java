import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.*;

public class HelixJump extends JPanel {
    static final int W = 430, H = 760;
    static final float PI = (float)Math.PI;
    
    int score = 0, best = 0, combo = 0, fireCount = 0;
    float ballY = 190, ballVel = 0;
    float towerRotation = 0; // in radians
    ArrayList<Ring> rings = new ArrayList<>();
    Random rand = new Random();
    boolean gameOver = false;
    int lastMouseX = 0;
    
    public static void main(String[] args) {
        JFrame f = new JFrame("Helix Jump Pro");
        HelixJump game = new HelixJump();
        f.add(game);
        f.setSize(W, H);
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        f.setLocationRelativeTo(null);
        f.setVisible(true);
        game.start();
    }
    
    HelixJump() {
        setBackground(Color.BLACK);
        // Initialize rings
        for (int i = 0; i < 15; i++) {
            rings.add(new Ring(340 + i * 90, i));
        }
        
        MouseAdapter mouse = new MouseAdapter() {
            public void mousePressed(MouseEvent e) {
                lastMouseX = e.getX();
                if (gameOver) {
                    resetGame();
                }
            }
            public void mouseDragged(MouseEvent e) {
                int dx = e.getX() - lastMouseX;
                towerRotation += dx * 0.008f;
                lastMouseX = e.getX();
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }
    
    void resetGame() {
        score = 0;
        combo = 0;
        fireCount = 0;
        ballY = 190;
        ballVel = 0;
        towerRotation = 0;
        gameOver = false;
        rings.clear();
        for (int i = 0; i < 15; i++) {
            rings.add(new Ring(340 + i * 90, i));
        }
    }
    
    void start() {
        new javax.swing.Timer(16, e -> {
            if (!gameOver) {
                update(0.016f);
            }
            repaint();
        }).start();
    }
    
    void update(float dt) {
        // Gravity
        float gravity = 1200 + score * 8;
        if (fireCount > 0) gravity += 600;
        ballVel += gravity * dt;
        
        float nextBallY = ballY + ballVel * dt;
        
        // Check collision with rings
        if (ballVel > 0) { // Only when falling down
            for (int i = 0; i < rings.size(); i++) {
                Ring ring = rings.get(i);
                float ringY = ring.y;
                
                // Check if ball crosses ring level
                if (ballY <= ringY && nextBallY >= ringY) {
                    // Calculate ball angle relative to tower rotation
                    float ballAngle = normalizeDegrees(-towerRotation * 180f / PI);
                    
                    // Check if ball is in gap
                    boolean inGap = angleInRange(ballAngle, ring.gapStart, ring.gapEnd);
                    
                    if (inGap) {
                        // Ball passed through gap - SUCCESS!
                        combo++;
                        score++;
                        
                        // Activate fire mode after 5 consecutive
                        if (combo >= 5 && fireCount == 0) {
                            fireCount = 5;
                        }
                        
                        // Remove this ring
                        rings.remove(i);
                        i--;
                        continue;
                    }
                    
                    // Check if in danger zone
                    boolean inDanger = ring.hasDanger && angleInRange(ballAngle, ring.dangerStart, ring.dangerEnd);
                    
                    if (inDanger) {
                        // Hit red zone - GAME OVER!
                        gameOver = true;
                        best = Math.max(best, score);
                        return;
                    }
                    
                    // Check if in fire mode
                    if (fireCount > 0) {
                        // Pierce through!
                        fireCount--;
                        score++;
                        if (fireCount == 0) {
                            combo = 0; // Reset combo after fire ends
                        }
                        rings.remove(i);
                        i--;
                        continue;
                    }
                    
                    // Hit safe colored area - bounce back
                    ballVel = -700;
                    nextBallY = ringY - 1;
                    combo = 0; // Reset combo
                    break;
                }
            }
        }
        
        ballY = nextBallY;
        
        // Camera follow - keep ball at 1/4 from top
        float targetY = 190;
        if (ballY < targetY) {
            float shift = targetY - ballY;
            ballY = targetY;
            // Move all rings down
            for (Ring ring : rings) {
                ring.y += shift;
            }
        }
        
        // Remove rings that went off screen
        rings.removeIf(ring -> ring.y < -100);
        
        // Add new rings at bottom
        while (rings.size() < 15) {
            float lastY = rings.isEmpty() ? 340 : rings.get(rings.size() - 1).y;
            rings.add(new Ring(lastY + 90, score + rings.size()));
        }
        
        best = Math.max(best, score);
    }
    
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        
        // Background gradient
        g.setPaint(new GradientPaint(0, 0, new Color(15, 20, 40), 0, H, new Color(10, 15, 30)));
        g.fillRect(0, 0, W, H);
        
        // Draw center tower pole
        float cx = W / 2f;
        g.setColor(new Color(80, 90, 120));
        g.fillRect((int)(cx - 12), 0, 24, H);
        
        // Draw rings
        for (Ring ring : rings) {
            if (ring.y > -100 && ring.y < H + 100) {
                drawRing(g, ring, cx);
            }
        }
        
        // Draw fire trail
        if (fireCount > 0) {
            g.setColor(new Color(255, 150, 50, 180));
            float flameHeight = 50 + fireCount * 8;
            for (int i = 0; i < 3; i++) {
                float offset = i * 15;
                g.fillOval((int)(cx - 15 + i * 2), (int)(ballY - 30 - offset - flameHeight * 0.3f), 30 - i * 4, (int)(flameHeight * 0.7f));
            }
        }
        
        // Draw ball
        RadialGradientPaint ballGrad = new RadialGradientPaint(
            cx - 8, ballY - 8, 35,
            new float[]{0, 1},
            new Color[]{Color.WHITE, fireCount > 0 ? new Color(255, 200, 100) : new Color(80, 230, 210)}
        );
        g.setPaint(ballGrad);
        g.fillOval((int)(cx - 25), (int)(ballY - 25), 50, 50);
        
        // HUD
        g.setColor(Color.WHITE);
        g.setFont(new Font("Arial", Font.BOLD, 48));
        g.drawString("" + score, 20, 60);
        
        g.setFont(new Font("Arial", Font.BOLD, 16));
        g.drawString("BEST: " + best, W - 100, 40);
        
        if (fireCount > 0) {
            g.setColor(new Color(255, 220, 100));
            g.setFont(new Font("Arial", Font.BOLD, 22));
            String fireText = "🔥 LỬA x" + fireCount + " 🔥";
            FontMetrics fm = g.getFontMetrics();
            g.drawString(fireText, (W - fm.stringWidth(fireText)) / 2, 100);
        } else if (combo > 0) {
            g.setColor(new Color(80, 230, 210));
            g.setFont(new Font("Arial", Font.BOLD, 18));
            String comboText = "COMBO x" + combo;
            FontMetrics fm = g.getFontMetrics();
            g.drawString(comboText, (W - fm.stringWidth(comboText)) / 2, 100);
        }
        
        // Game over screen
        if (gameOver) {
            g.setColor(new Color(0, 0, 0, 180));
            g.fillRect(0, 0, W, H);
            
            g.setColor(Color.WHITE);
            g.setFont(new Font("Arial", Font.BOLD, 48));
            String gameOverText = "GAME OVER";
            FontMetrics fm = g.getFontMetrics();
            g.drawString(gameOverText, (W - fm.stringWidth(gameOverText)) / 2, H / 2 - 50);
            
            g.setFont(new Font("Arial", Font.BOLD, 32));
            String scoreText = "ĐIỂM: " + score;
            fm = g.getFontMetrics();
            g.drawString(scoreText, (W - fm.stringWidth(scoreText)) / 2, H / 2 + 10);
            
            g.setFont(new Font("Arial", Font.BOLD, 20));
            String retryText = "CLICK ĐỂ CHƠI LẠI";
            fm = g.getFontMetrics();
            g.drawString(retryText, (W - fm.stringWidth(retryText)) / 2, H / 2 + 60);
        }
    }
    
    void drawRing(Graphics2D g, Ring ring, float cx) {
        float ringY = ring.y;
        float radius = 140;
        float thickness = 45; // Ring height/thickness
        
        // Draw ring with isometric view - looking down at angle
        int segments = 80;
        
        // First pass: draw back/bottom parts
        for (int i = 0; i < segments; i++) {
            float angle1 = (i / (float)segments) * 360;
            float angle2 = ((i + 1) / (float)segments) * 360;
            
            float worldAngle1 = normalizeDegrees(angle1 - towerRotation * 180f / PI);
            float worldAngle2 = normalizeDegrees(angle2 - towerRotation * 180f / PI);
            
            boolean inGap = angleInRange(worldAngle1, ring.gapStart, ring.gapEnd) && 
                           angleInRange(worldAngle2, ring.gapStart, ring.gapEnd);
            if (inGap) continue;
            
            boolean inDanger = ring.hasDanger && 
                             (angleInRange(worldAngle1, ring.dangerStart, ring.dangerEnd) || 
                              angleInRange(worldAngle2, ring.dangerStart, ring.dangerEnd));
            
            float rad1 = angle1 * PI / 180f;
            float rad2 = angle2 * PI / 180f;
            
            float z1 = (float)Math.cos(rad1);
            float z2 = (float)Math.cos(rad2);
            float x1 = cx + (float)Math.sin(rad1) * radius;
            float x2 = cx + (float)Math.sin(rad2) * radius;
            
            // Draw side face (darker)
            if (z1 > 0 || z2 > 0) {
                Color color = inDanger ? new Color(180, 30, 50) : ring.color.darker();
                g.setColor(color);
                
                int[] xp = {(int)x1, (int)x2, (int)x2, (int)x1};
                int[] yp = {(int)(ringY - z1 * radius * 0.25f), 
                           (int)(ringY - z2 * radius * 0.25f),
                           (int)(ringY - z2 * radius * 0.25f + thickness),
                           (int)(ringY - z1 * radius * 0.25f + thickness)};
                g.fillPolygon(xp, yp, 4);
            }
        }
        
        // Second pass: draw top surface
        for (int i = 0; i < segments; i++) {
            float angle1 = (i / (float)segments) * 360;
            float angle2 = ((i + 1) / (float)segments) * 360;
            
            float worldAngle1 = normalizeDegrees(angle1 - towerRotation * 180f / PI);
            float worldAngle2 = normalizeDegrees(angle2 - towerRotation * 180f / PI);
            
            boolean inGap = angleInRange(worldAngle1, ring.gapStart, ring.gapEnd) && 
                           angleInRange(worldAngle2, ring.gapStart, ring.gapEnd);
            if (inGap) continue;
            
            boolean inDanger = ring.hasDanger && 
                             (angleInRange(worldAngle1, ring.dangerStart, ring.dangerEnd) || 
                              angleInRange(worldAngle2, ring.dangerStart, ring.dangerEnd));
            
            float rad1 = angle1 * PI / 180f;
            float rad2 = angle2 * PI / 180f;
            
            float z1 = (float)Math.cos(rad1);
            float z2 = (float)Math.cos(rad2);
            float x1 = cx + (float)Math.sin(rad1) * radius;
            float x2 = cx + (float)Math.sin(rad2) * radius;
            float y1 = ringY - z1 * radius * 0.25f;
            float y2 = ringY - z2 * radius * 0.25f;
            
            // Top surface (brighter)
            Color color = inDanger ? new Color(255, 50, 70) : ring.color;
            float brightness = 0.7f + z1 * 0.3f;
            color = new Color(
                Math.max(0, Math.min(255, (int)(color.getRed() * brightness))),
                Math.max(0, Math.min(255, (int)(color.getGreen() * brightness))),
                Math.max(0, Math.min(255, (int)(color.getBlue() * brightness)))
            );
            
            g.setColor(color);
            g.setStroke(new BasicStroke(thickness * 0.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine((int)x1, (int)y1, (int)x2, (int)y2);
        }
        
        // Draw center pole
        g.setColor(new Color(120, 130, 150));
        g.fillOval((int)(cx - 18), (int)(ringY - 18), 36, 36);
        g.setColor(new Color(80, 90, 110));
        g.fillOval((int)(cx - 12), (int)(ringY - 12), 24, 24);
    }
    
    // Check if angle is within range (handles wraparound)
    boolean angleInRange(float angle, float start, float end) {
        angle = normalizeDegrees(angle);
        start = normalizeDegrees(start);
        end = normalizeDegrees(end);
        
        if (start <= end) {
            return angle >= start && angle <= end;
        } else {
            // Wraparound case
            return angle >= start || angle <= end;
        }
    }
    
    // Normalize angle to 0-360 range
    float normalizeDegrees(float angle) {
        angle = angle % 360;
        if (angle < 0) angle += 360;
        return angle;
    }
    
    class Ring {
        float y;
        float gapStart, gapEnd; // Gap angles in degrees
        float dangerStart, dangerEnd; // Danger zone angles in degrees
        boolean hasDanger;
        Color color;
        
        Ring(float y, int index) {
            this.y = y;
            
            // Create gap (90-120 degrees wide)
            float gapCenter = rand.nextFloat() * 360;
            float gapWidth = 90 + rand.nextFloat() * 30;
            gapStart = gapCenter - gapWidth / 2;
            gapEnd = gapCenter + gapWidth / 2;
            
            // Create danger zone (opposite side of gap, 50-80 degrees wide)
            hasDanger = index >= 2; // No danger on first 2 rings
            if (hasDanger) {
                float dangerCenter = gapCenter + 180 + (rand.nextFloat() - 0.5f) * 60;
                float dangerWidth = 50 + rand.nextFloat() * 30 + Math.min(20, index * 0.5f);
                dangerStart = dangerCenter - dangerWidth / 2;
                dangerEnd = dangerCenter + dangerWidth / 2;
            }
            
            // Assign color
            Color[] colors = {
                new Color(232, 184, 109),
                new Color(255, 107, 157),
                new Color(157, 127, 255),
                new Color(80, 230, 210)
            };
            color = colors[index % colors.length];
        }
    }
}

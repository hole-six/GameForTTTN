import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.*;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;

import java.util.*;

public class HelixJumpFX extends Application {
    private static final int WIDTH = 430;
    private static final int HEIGHT = 760;
    private static final float TAU = (float)(2 * Math.PI);
    
    private GameState state = new GameState();
    private float rotation = 0;
    private double lastMouseX = 0;
    
    public static void main(String[] args) {
        launch(args);
    }
    
    @Override
    public void start(Stage stage) {
        Canvas canvas = new Canvas(WIDTH, HEIGHT);
        GraphicsContext gc = canvas.getGraphicsContext2D();
        
        canvas.setOnMouseDragged(e -> {
            double delta = e.getX() - lastMouseX;
            rotation += delta * 0.01f;
            lastMouseX = e.getX();
        });
        
        canvas.setOnMousePressed(e -> lastMouseX = e.getX());
        
        new AnimationTimer() {
            private long lastUpdate = 0;
            
            @Override
            public void handle(long now) {
                if (lastUpdate == 0) {
                    lastUpdate = now;
                    return;
                }
                
                float dt = (now - lastUpdate) / 1_000_000_000f;
                lastUpdate = now;
                
                state = state.update(Math.min(dt, 0.033f), rotation);
                render(gc);
            }
        }.start();
        
        StackPane root = new StackPane(canvas);
        Scene scene = new Scene(root, WIDTH, HEIGHT);
        stage.setTitle("Helix Jump Pro - Preview");
        stage.setScene(scene);
        stage.setResizable(false);
        stage.show();
    }
    
    private void render(GraphicsContext gc) {
        // Background
        LinearGradient bg = new LinearGradient(0, 0, 0, HEIGHT, false, CycleMethod.NO_CYCLE,
            new Stop(0, Color.rgb(15, 20, 40)),
            new Stop(0.5, Color.rgb(30, 40, 65)),
            new Stop(1, Color.rgb(10, 15, 30))
        );
        gc.setFill(bg);
        gc.fillRect(0, 0, WIDTH, HEIGHT);
        
        // Tower
        LinearGradient tower = new LinearGradient(WIDTH * 0.45, 0, WIDTH * 0.55, 0, false, CycleMethod.NO_CYCLE,
            new Stop(0, Color.rgb(50, 60, 90)),
            new Stop(1, Color.rgb(140, 160, 200))
        );
        gc.setFill(tower);
        gc.fillRoundRect(WIDTH * 0.47, 0, WIDTH * 0.06, HEIGHT, 20, 20);
        
        // Rings
        for (Ring ring : state.rings) {
            if (ring.y * HEIGHT < HEIGHT + 100) {
                drawRing3D(gc, ring);
            }
        }
        
        // Fire trail
        if (state.firePierce > 0) {
            float ballY = HEIGHT * state.ballY;
            float flameHeight = 40 * (2.5f + state.firePierce * 0.3f);
            gc.setFill(Color.rgb(255, 150, 50, 0.9));
            gc.fillOval(WIDTH * 0.5 - 20, ballY - 20 - flameHeight * 0.4 - 20, 40, 40);
        }
        
        // Ball
        RadialGradient ballGrad = new RadialGradient(0, 0, 0.3, 0.3, 0.5, true, CycleMethod.NO_CYCLE,
            new Stop(0, Color.WHITE),
            new Stop(1, state.firePierce > 0 ? Color.rgb(255, 200, 100) : Color.rgb(80, 230, 210))
        );
        gc.setFill(ballGrad);
        gc.fillOval(WIDTH * 0.5 - 30, HEIGHT * state.ballY - 30, 60, 60);
        
        // Glow
        gc.setFill(Color.rgb(80, 230, 210, 0.3));
        gc.fillOval(WIDTH * 0.5 - 75, HEIGHT * state.ballY - 75, 150, 150);
        
        // HUD
        gc.setFill(Color.WHITE);
        gc.setFont(Font.font("Arial", FontWeight.BOLD, 56));
        gc.fillText(String.valueOf(state.score), 24, 70);
        
        gc.setFont(Font.font("Arial", FontWeight.BOLD, 18));
        gc.fillText("BEST " + state.best, WIDTH - 120, 50);
        
        if (state.firePierce > 0) {
            gc.setFill(Color.rgb(255, 220, 100));
            gc.setFont(Font.font("Arial", FontWeight.BOLD, 24));
            gc.fillText("🔥 LỬA x" + state.firePierce + " 🔥", WIDTH * 0.5 - 80, 120);
        }
    }
    
    private void drawRing3D(GraphicsContext gc, Ring ring) {
        float cx = WIDTH * 0.5f;
        float cy = HEIGHT * ring.y;
        float r = WIDTH * 0.36f;
        float thickness = 50f;
        int segments = 60;
        
        for (int i = 0; i < segments; i++) {
            float angle1 = (i / (float)segments) * TAU;
            float angle2 = ((i + 1) / (float)segments) * TAU;
            float worldAngle1 = (float)Math.toDegrees(angle1 + rotation);
            float worldAngle2 = (float)Math.toDegrees(angle2 + rotation);
            
            if (isInArc(worldAngle1, ring.gapAngle, ring.gapSize) && 
                isInArc(worldAngle2, ring.gapAngle, ring.gapSize)) continue;
            
            float x1 = cx + (float)Math.sin(angle1) * r;
            float y1 = cy - (float)Math.cos(angle1) * r * 0.25f;
            float x2 = cx + (float)Math.sin(angle2) * r;
            float y2 = cy - (float)Math.cos(angle2) * r * 0.25f;
            
            boolean isDanger = ring.dangerSize > 0 && 
                (isInArc(worldAngle1, ring.dangerAngle, ring.dangerSize) ||
                 isInArc(worldAngle2, ring.dangerAngle, ring.dangerSize));
            
            Color color = isDanger ? Color.rgb(255, 80, 100) : ring.color;
            float brightness = 0.5f + (float)Math.cos(angle1) * 0.5f;
            Color shadedColor = color.deriveColor(0, 1, brightness, 1);
            
            gc.setStroke(shadedColor);
            gc.setLineWidth(thickness);
            gc.setLineCap(javafx.scene.shape.StrokeLineCap.ROUND);
            gc.strokeLine(x1, y1, x2, y2);
        }
        
        gc.setFill(Color.rgb(255, 255, 255, 0.9));
        gc.fillOval(cx - r * 0.09, cy - r * 0.09, r * 0.18, r * 0.18);
    }
    
    private boolean isInArc(float angle, float center, float size) {
        angle = normalizeAngle(angle);
        center = normalizeAngle(center);
        float start = normalizeAngle(center - size * 0.5f);
        float end = normalizeAngle(center + size * 0.5f);
        
        if (start <= end) {
            return angle >= start && angle <= end;
        } else {
            return angle >= start || angle <= end;
        }
    }
    
    private float normalizeAngle(float angle) {
        angle %= 360;
        if (angle < 0) angle += 360;
        return angle;
    }
}

class GameState {
    int score = 0;
    int best = 0;
    int combo = 0;
    int firePierce = 0;
    float ballY = 0.25f;
    float ballVelocity = 0;
    List<Ring> rings;
    long lastCollision = 0;
    
    GameState() {
        rings = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            rings.add(new Ring(i, 0));
        }
    }
    
    GameState update(float dt, float rotation) {
        float gravity = 1800 + score * 12 + (firePierce > 0 ? 800 : 0);
        ballVelocity += gravity * dt;
        float newBallY = ballY + ballVelocity * dt;
        
        // Collision
        if (ballVelocity > 0) {
            long now = System.currentTimeMillis();
            for (Ring ring : new ArrayList<>(rings)) {
                if (ballY + 0.02f <= ring.y && newBallY + 0.02f >= ring.y) {
                    if (now - lastCollision < 50) continue;
                    lastCollision = now;
                    
                    float ballAngle = normalizeAngle(-rotation);
                    boolean inGap = isInArc(ballAngle, ring.gapAngle, ring.gapSize);
                    boolean inDanger = ring.dangerSize > 0 && isInArc(ballAngle, ring.dangerAngle, ring.dangerSize);
                    
                    if (inGap) {
                        combo++;
                        score++;
                        if (combo >= 5 && firePierce == 0) firePierce = 5;
                        rings.remove(ring);
                    } else if (firePierce > 0) {
                        firePierce--;
                        score++;
                        rings.remove(ring);
                        if (firePierce == 0) combo = 0;
                    } else if (inDanger) {
                        return new GameState();
                    } else {
                        newBallY = ring.y - 0.02f;
                        ballVelocity = -900;
                        combo = 0;
                    }
                    break;
                }
            }
        }
        
        ballY = newBallY;
        
        // Keep ball in view
        if (ballY < 0.25f) {
            float delta = 0.25f - ballY;
            ballY += delta;
            for (Ring ring : rings) ring.y += delta;
        }
        
        // Manage rings
        rings.removeIf(r -> r.y < -0.24f);
        while (rings.size() < 20) {
            float lastY = rings.isEmpty() ? 0.45f : rings.get(rings.size() - 1).y;
            rings.add(new Ring(rings.size(), score, lastY + 0.12f));
        }
        
        best = Math.max(best, score);
        return this;
    }
    
    private boolean isInArc(float angle, float center, float size) {
        angle = normalizeAngle(angle);
        center = normalizeAngle(center);
        float start = normalizeAngle(center - size * 0.5f);
        float end = normalizeAngle(center + size * 0.5f);
        return (start <= end) ? (angle >= start && angle <= end) : (angle >= start || angle <= end);
    }
    
    private float normalizeAngle(float angle) {
        angle %= 360;
        if (angle < 0) angle += 360;
        return angle;
    }
}

class Ring {
    float y;
    float gapAngle;
    float gapSize;
    float dangerAngle;
    float dangerSize;
    Color color;
    
    Ring(int index, int score) {
        this(index, score, 0.45f + index * 0.12f);
    }
    
    Ring(int index, int score, float y) {
        this.y = y;
        this.gapAngle = (float)(Math.random() * 360);
        this.gapSize = 1.1f + (float)(Math.random() * 0.3);
        this.dangerAngle = gapAngle + (Math.random() > 0.5 ? 1 : -1) * (130 + (float)(Math.random() * 60));
        this.dangerSize = index < 2 ? 0 : 0.5f + Math.min(0.3f, score * 0.01f) + (float)(Math.random() * 0.2);
        
        Color[] colors = {
            Color.rgb(232, 184, 109),
            Color.rgb(255, 107, 157),
            Color.rgb(157, 127, 255),
            Color.rgb(80, 230, 210)
        };
        this.color = colors[index % 4];
    }
}

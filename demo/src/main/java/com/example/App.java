package com.example;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.Set;

import com.example.sprites.Asteroid;
import com.example.sprites.Circle;
import com.example.sprites.Triangle;
import com.example.sprites.Diamond;
import com.example.sprites.Hexagon;
import com.example.sprites.Octagon;
import com.example.sprites.StarBurst;
import com.example.sprites.Enemy;

import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Pane;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.stage.Stage;

public class App extends Application {

    window win = new window();
    private final Set<KeyCode> activeKeys = new HashSet<>();
    private final Star[] stars = createStars();
    private final List<Asteroid> asteroids = new ArrayList<>();
    private final List<Enemy> mobs = new ArrayList<>();
    private final List<PlayerBullet> playerBullets = new ArrayList<>();
    private long asteroidRegionX = Long.MIN_VALUE;
    private long asteroidRegionY = Long.MIN_VALUE;
    private Enemy target;
    private MediaPlayer backgroundMusic;
    private final List<String> musicTracks = new ArrayList<>(List.of(
            "nebula.mp3", "retro-ending.mp3", "singularity_action.mp3", "tense_drive.mp3", "warp_drive.mp3"));
    private int nextTrack;
    private GameAudio audio;
    private boolean shootRequested;
    private double playerFireCooldown;
    private double zoom = 1.0;
    private int currentWave = 1;
    private static final double MIN_ZOOM = 0.5;
    private static final double MAX_ZOOM = 2.5;
    private static final double GRID_SPACING = 120.0;
    private static final double STAR_PARALLAX = 0.35;
    private static final int INITIAL_CIRCLE_COUNT = 10;
    private static final int ADDITIONAL_CIRCLES_PER_WAVE = 3;
    private static final double ASTEROID_CELL_SIZE = 360.0;
    private static final int ASTEROID_CELL_RADIUS = 5;
    private static final int PLAYER_MAX_HEALTH = 100;
    private static final int CIRCLE_DAMAGE = 5;
    private static final double PLAYER_DAMAGE_COOLDOWN = 0.75;
		private static final double FIRE_COOLDOWN = 0.2;        
    private int playerHealth = PLAYER_MAX_HEALTH;
    private double playerDamageCooldown;
    private boolean gameOver;
		private long lastFrameNanos = -1;
		private static final double MAX_DT = 0.05; 
		private static final double ARROW_EDGE_MARGIN = 40;   // how far inside the window edge arrows sit
		private static final double ARROW_SIZE = 14;          // arrow length 
		private static final int WAVES_PER_NEW_ENEMY = 1;
    private static final int ENEMY_KINDS = 5;
																													
    @Override
    public void start(Stage stage) {
        Canvas canvas = new Canvas(win.window_width, win.window_height);
        GraphicsContext gc = canvas.getGraphicsContext2D();
        Canvas sprintEffectCanvas = new Canvas(win.window_width, win.window_height);
        GraphicsContext sprintEffectGc = sprintEffectCanvas.getGraphicsContext2D();
        sprintEffectCanvas.setMouseTransparent(true);

        Triangle triangle = new Triangle(
                (win.window_width - 100) / 4.0,
                (win.window_height - 100) / 4.0,
                Color.LIGHTBLUE);

				Text text = new Text(0, 40, "");
        text.setFont(Font.font("Arial", FontWeight.BOLD, FontPosture.REGULAR, 14));

        text.setFill(Color.WHITE);
        text.setStroke(Color.LIGHTGRAY);

        text.setStrokeWidth(0.5);

        Pane root = new Pane(canvas, triangle, sprintEffectCanvas, text);
        root.setPrefSize(win.window_width, win.window_height);

        root.setFocusTraversable(true);
        Scene scene = new Scene(root, win.window_width, win.window_height);

        scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (activeKeys.add(event.getCode())) {
                if (event.getCode() == KeyCode.E) cycleTarget(triangle, 1);
                if (event.getCode() == KeyCode.Q) cycleTarget(triangle, -1);
                if (event.getCode() == KeyCode.SPACE) shootRequested = true;
                if (event.getCode() == KeyCode.R && gameOver) restartGame(triangle);
            }
        });
        scene.addEventFilter(KeyEvent.KEY_RELEASED, event -> activeKeys.remove(event.getCode()));
        scene.addEventFilter(ScrollEvent.SCROLL, event -> {
            zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM,
                    zoom * Math.pow(1.1, event.getDeltaY() / 40.0)));
            event.consume();
        });

        stage.setScene(scene);
        stage.setResizable(false);

        stage.show();
        root.requestFocus();

        updateAsteroidsNear(triangle);
        spawnMobs(triangle);
        target = findNearestTarget(triangle);
        audio = new GameAudio();
        startBackgroundMusic();

        new AnimationTimer() {
            @Override
            public void handle(long now) {
							  double dt = lastFrameNanos < 0 ? 0 : Math.min((now - lastFrameNanos) / 1_000_000_000.0, MAX_DT);
								lastFrameNanos = now;

                if (!gameOver) {
 										updatePlayer(triangle, dt);
										updateMobs(triangle, dt);
										ensureTarget(triangle);
										firePlayerBullet(triangle, dt);
										updatePlayerBullets(dt);
										startNextWaveIfCleared(triangle);
                }

                audio.updateBoost(!gameOver && triangle.isSprinting(), triangle.getSprintEnergyRatio());
                render(gc, sprintEffectGc, triangle, now);
                if (gameOver) {
                    text.setText("Ship destroyed - press R to restart");
                    text.setFill(Color.ORANGERED);
                } else {
                    text.setText(String.format("Wave: %d   Targets left: %d",
                            currentWave, mobs.size()));
                    text.setFill(Color.WHITE);

                    // Anchor to the top-right corner
                    double textWidth = text.getLayoutBounds().getWidth();
                    text.setX(win.window_width - textWidth - 20);
                    text.setY(40);
                }
            }
        }.start();
    }

    private void startBackgroundMusic() {
        Collections.shuffle(musicTracks);
        playNextTrack();
    }

    private void playNextTrack() {
        String track = musicTracks.get(nextTrack);
        nextTrack = (nextTrack + 1) % musicTracks.size();
        var musicUrl = App.class.getResource("/com/example/music/" + track);
        if (musicUrl == null) {
            throw new IllegalStateException("Missing background music resource: " + track);
        }

        MediaPlayer player = new MediaPlayer(new Media(musicUrl.toExternalForm()));
        player.setOnEndOfMedia(() -> {
            if (backgroundMusic != player) return;
            player.dispose();
            playNextTrack();
        });
        player.setVolume(0.25);
        player.setOnReady(player::play);
        player.setOnError(() -> {
            Throwable error = player.getError();
            System.err.println("Background music playback failed: "
                    + (error == null ? "unknown media error" : error.getMessage()));
        });
        backgroundMusic = player;
    }

    private void spawnMobs(Triangle triangle) {
        Random spawnRng = new Random();
        int enemyCount = INITIAL_CIRCLE_COUNT + (currentWave - 1) * ADDITIONAL_CIRCLES_PER_WAVE;
        // Wave 1-3: 1 kind, wave 4-6: 2 kinds, ... capped at ENEMY_KINDS
        int unlockedKinds = Math.min(ENEMY_KINDS, 1 + (currentWave - 1) / WAVES_PER_NEW_ENEMY);
        for (int i = 0; i < enemyCount; i++) {
            double angle = spawnRng.nextDouble() * Math.PI * 2;
            double distance = 400 + spawnRng.nextDouble() * 250;
            double x = triangle.getWorldX() + 25 + Math.cos(angle) * distance;
            double y = triangle.getWorldY() + 25 + Math.sin(angle) * distance;
            int kind = spawnRng.nextInt(unlockedKinds);
            mobs.add(createEnemy(kind, x, y, currentWave));
        }
    }

    private Enemy createEnemy(int kind, double x, double y, int wave) {
        return switch (kind) {
            case 1 -> new Diamond(x, y, wave);
            case 2 -> new Hexagon(x, y, wave);
            case 3 -> new StarBurst(x, y, wave);
            case 4 -> new Octagon(x, y, wave);
            default -> new Circle(x, y, wave);
        };
    }

    private void updateAsteroidsNear(Triangle triangle) {
        long centerCellX = (long) Math.floor((triangle.getWorldX() + 25) / ASTEROID_CELL_SIZE);
        long centerCellY = (long) Math.floor((triangle.getWorldY() + 25) / ASTEROID_CELL_SIZE);
        if (centerCellX == asteroidRegionX && centerCellY == asteroidRegionY) return;

        asteroidRegionX = centerCellX;
        asteroidRegionY = centerCellY;
        asteroids.clear();
        for (long cellX = centerCellX - ASTEROID_CELL_RADIUS;
                cellX <= centerCellX + ASTEROID_CELL_RADIUS; cellX++) {
            for (long cellY = centerCellY - ASTEROID_CELL_RADIUS;
                    cellY <= centerCellY + ASTEROID_CELL_RADIUS; cellY++) {
                long seed = cellX * 73856093L ^ cellY * 19349663L;
                Random cellRng = new Random(seed);
                if (cellRng.nextDouble() < 0.58) continue;

                double x = (cellX + 0.5) * ASTEROID_CELL_SIZE
                        + (cellRng.nextDouble() - 0.5) * 130;
                double y = (cellY + 0.5) * ASTEROID_CELL_SIZE
                        + (cellRng.nextDouble() - 0.5) * 130;
                double radius = 36 + cellRng.nextDouble() * 38;
                asteroids.add(new Asteroid(x, y, radius, cellRng));
            }
        }
    }

    private void startNextWaveIfCleared(Triangle triangle) {
        if (mobs.isEmpty() && !gameOver) {
            currentWave++;
            spawnMobs(triangle);
        }
    }

    private void restartGame(Triangle triangle) {
        playerHealth = PLAYER_MAX_HEALTH;
        currentWave = 1;
        playerDamageCooldown = 0;
        playerFireCooldown = 0;
        shootRequested = false;
        gameOver = false;
        playerBullets.clear();
        mobs.clear();
        asteroidRegionX = Long.MIN_VALUE;
        asteroidRegionY = Long.MIN_VALUE;
        updateAsteroidsNear(triangle);
        spawnMobs(triangle);
        target = findNearestTarget(triangle);
    }

		private void updatePlayer(Triangle triangle, double dt) {
                updateAsteroidsNear(triangle);
				if (activeKeys.contains(KeyCode.W)) triangle.moveUp();
				if (activeKeys.contains(KeyCode.S)) triangle.moveDown();
				if (activeKeys.contains(KeyCode.A)) triangle.moveLeft();
				if (activeKeys.contains(KeyCode.D)) triangle.moveRight();

                triangle.setSprintRequested(activeKeys.contains(KeyCode.SHIFT));
				triangle.updateMovement(dt);
                for (Asteroid asteroid : asteroids) {
                    triangle.resolveCircleCollision(asteroid.getX(), asteroid.getY(), asteroid.getRadius());
                }
				triangle.updateRotation(dt);

				triangle.setTranslateX(win.window_width / 2.0 - 25.0);
				triangle.setTranslateY(win.window_height / 2.0 - 25.0);
				triangle.setScaleX(zoom);
				triangle.setScaleY(zoom);

				// blink period of 8 frames at 60 fps, now in seconds
				boolean blinkOff = playerDamageCooldown > 0 && ((int) (playerDamageCooldown * 60) % 8) < 4;
				triangle.setOpacity(blinkOff ? 0.4 : 1.0);
		}

		private void updateMobs(Triangle triangle, double dt) {
				if (playerDamageCooldown > 0) {
						playerDamageCooldown = Math.max(0, playerDamageCooldown - dt);
				}
				double px = triangle.getWorldX() + 25.0;
				double py = triangle.getWorldY() + 25.0;

				for (Enemy mob : mobs) {
						if (mob.update(px, py, triangle.getVx(), triangle.getVy(), dt, mobs, asteroids)) {
							audio.playEnemyShot();
						}
						int hits = mob.checkBulletHits(px, py, 20);
						if (hits > 0 && playerDamageCooldown == 0) {
								playerHealth = Math.max(0, playerHealth - CIRCLE_DAMAGE);
								playerDamageCooldown = PLAYER_DAMAGE_COOLDOWN;
								gameOver = playerHealth == 0;
						}
				}
				mobs.removeIf(Enemy::isDead);
		}

    private void cycleTarget(Triangle triangle, int direction) {
        if (mobs.isEmpty()) {
            target = null;
            return;
        }

        int currentIndex = mobs.indexOf(target);
        if (currentIndex < 0) {
            target = findNearestTarget(triangle);
            return;
        }

        int nextIndex = (currentIndex + direction + mobs.size()) % mobs.size();
        target = mobs.get(nextIndex);
    }

    private void ensureTarget(Triangle triangle) {
        if (target == null || target.isDead() || !mobs.contains(target)
                || !isOnScreen(target, triangle)) {
            target = findNearestOnScreenEnemy(triangle);
        }
    }

    private Enemy findNearestOnScreenEnemy(Triangle triangle) {
        double px = triangle.getWorldX() + 25.0;
        double py = triangle.getWorldY() + 25.0;
        Enemy nearest = null;
        double nearestDistance = Double.MAX_VALUE;

        for (Enemy mob : mobs) {
            if (!isOnScreen(mob, triangle)) continue;
            double distance = Math.hypot(mob.getX() - px, mob.getY() - py);
            if (distance < nearestDistance) {
                nearest = mob;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    private Enemy findNearestTarget(Triangle triangle) {
        double px = triangle.getWorldX() + 25.0;
        double py = triangle.getWorldY() + 25.0;
        Enemy nearest = null;
        double nearestDistance = Double.MAX_VALUE;

        for (Enemy mob : mobs) {
            double distance = Math.hypot(mob.getX() - px, mob.getY() - py);
            if (distance < nearestDistance) {
                nearest = mob;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

		private boolean isOnScreen(Enemy mob, Triangle triangle) {
				double playerX = triangle.getWorldX() + 25.0;
				double playerY = triangle.getWorldY() + 25.0;
				// Count a mob as on screen while any part of it is visible
				double halfW = win.window_width / (2.0 * zoom) + mob.getRadius();
				double halfH = win.window_height / (2.0 * zoom) + mob.getRadius();
				return Math.abs(mob.getX() - playerX) <= halfW
								&& Math.abs(mob.getY() - playerY) <= halfH;
		}

		private void drawOffscreenIndicators(GraphicsContext gc, Triangle triangle) {
				double centerX = win.window_width / 2.0;
				double centerY = win.window_height / 2.0;
				double playerX = triangle.getWorldX() + 25.0;
				double playerY = triangle.getWorldY() + 25.0;
				double maxX = centerX - ARROW_EDGE_MARGIN;
				double maxY = centerY - ARROW_EDGE_MARGIN;

				for (Enemy mob : mobs) {
						if (isOnScreen(mob, triangle)) continue;

						// Direction from the player to the mob, in screen space (zoom applied)
						double dx = (mob.getX() - playerX) * zoom;
						double dy = (mob.getY() - playerY) * zoom;
						double len = Math.hypot(dx, dy);
						if (len == 0) continue;
						double ux = dx / len;
						double uy = dy / len;

						// Walk along the ray from the center until it hits the inset edge rectangle
						double tx = Math.abs(ux) > 1e-9 ? maxX / Math.abs(ux) : Double.MAX_VALUE;
						double ty = Math.abs(uy) > 1e-9 ? maxY / Math.abs(uy) : Double.MAX_VALUE;
						double t = Math.min(tx, ty);

						double arrowX = centerX + ux * t;
						double arrowY = centerY + uy * t;
						double angle = Math.toDegrees(Math.atan2(uy, ux));

						gc.save();
						gc.translate(arrowX, arrowY);
						gc.rotate(angle);
						gc.setFill(mob == target ? Color.LIME : Color.CRIMSON);
						gc.setStroke(Color.BLACK);
						gc.setLineWidth(1.5);
						double[] xs = { ARROW_SIZE, -ARROW_SIZE * 0.6, -ARROW_SIZE * 0.6 };
						double[] ys = { 0, -ARROW_SIZE * 0.7, ARROW_SIZE * 0.7 };
						gc.fillPolygon(xs, ys, 3);
						gc.strokePolygon(xs, ys, 3);
						gc.restore();
				}
		}

    private void firePlayerBullet(Triangle triangle, double dt) {
        if (gameOver) return;
        if (playerFireCooldown > 0) playerFireCooldown = Math.max(0, playerFireCooldown - dt);
        if (!shootRequested && (!activeKeys.contains(KeyCode.SPACE) || playerFireCooldown > 0)) return;
        shootRequested = false;

        if (target == null || target.isDead() || !isOnScreen(target, triangle)) return;

        double startX = triangle.getWorldX() + 25.0;
        double startY = triangle.getWorldY() + 25.0;
        double dx = target.getX() - startX;
        double dy = target.getY() - startY;
        double distance = Math.hypot(dx, dy);
        if (distance == 0) return;

        double speed = PlayerBullet.SPEED;
        playerBullets.add(new PlayerBullet(startX, startY, target,
                dx / distance * speed, dy / distance * speed));
        audio.playPlayerShot();
        playerFireCooldown = FIRE_COOLDOWN;
    }

    private void updatePlayerBullets(double dt) {
				Iterator<PlayerBullet> bullets = playerBullets.iterator();
				while (bullets.hasNext()) {
						PlayerBullet bullet = bullets.next();
						if (bullet.target.isDead() || !mobs.contains(bullet.target)) {
								bullets.remove();
								continue;
						}

						double dx = bullet.target.getX() - bullet.x;
						double dy = bullet.target.getY() - bullet.y;
						double distance = Math.hypot(dx, dy);
                        double previousX = bullet.x;
                        double previousY = bullet.y;
						if (distance > 0) {
								bullet.vx = dx / distance * PlayerBullet.SPEED;
								bullet.vy = dy / distance * PlayerBullet.SPEED;
						}
						bullet.x += bullet.vx * dt;
						bullet.y += bullet.vy * dt;
						bullet.life -= dt;

                        boolean blocked = false;
                        for (Asteroid asteroid : asteroids) {
                            if (asteroid.blocksSegment(previousX, previousY, bullet.x, bullet.y, PlayerBullet.RADIUS)) {
                                blocked = true;
                                break;
                            }
                        }
						if (blocked) {
								bullets.remove();
						} else if (Math.hypot(bullet.x - bullet.target.getX(), bullet.y - bullet.target.getY())
										<= bullet.target.getRadius() + PlayerBullet.RADIUS) {
								bullet.target.damage(1);
								if (bullet.target.isDead()) {
								    audio.playEnemyKilled();
								}
								bullets.remove();
						} else if (bullet.life <= 0) {
								bullets.remove();
						}
				}
		}

    private void render(GraphicsContext gc, GraphicsContext sprintEffectGc, Triangle triangle, long now) {
        gc.setFill(Color.rgb(3, 5, 20));
        gc.fillRect(0, 0, win.window_width, win.window_height);

        gc.save();
        gc.translate(win.window_width / 2.0, win.window_height / 2.0);
        gc.scale(zoom, zoom);
        gc.translate(-win.window_width / 2.0, -win.window_height / 2.0);

        double cameraX = triangle.getWorldX() + 25.0 - win.window_width / 2.0;
        double cameraY = triangle.getWorldY() + 25.0 - win.window_height / 2.0;
        double time = now / 1_000_000_000.0;

        // drawStars(gc, cameraX, cameraY, time);
        drawGrid(gc, triangle);

        for (Enemy mob : mobs) {
            mob.draw(gc, cameraX, cameraY, mob == target);
        }

        gc.setFill(Color.LIMEGREEN);
        for (PlayerBullet bullet : playerBullets) {
            gc.fillOval(bullet.x - cameraX - PlayerBullet.RADIUS,
                    bullet.y - cameraY - PlayerBullet.RADIUS,
                    PlayerBullet.RADIUS * 2, PlayerBullet.RADIUS * 2);
        }
        for (Asteroid asteroid : asteroids) {
            asteroid.draw(gc, cameraX, cameraY);
        }
        gc.restore();

				drawOffscreenIndicators(gc, triangle);
        drawHealthBar(gc);
        drawSprintBar(gc, triangle);
        drawShipSprintEffect(sprintEffectGc, triangle, time);
    }

    private void drawHealthBar(GraphicsContext gc) {
        double x = 20;
        double y = 30;
        double width = 200;
        double height = 14;
        double healthRatio = playerHealth / (double) PLAYER_MAX_HEALTH;

        gc.setFill(Color.rgb(25, 34, 48, 0.95));
        gc.fillRoundRect(x, y, width, height, 6, 6);
        gc.setFill(healthRatio > 0.5 ? Color.LIMEGREEN
                : healthRatio > 0.25 ? Color.GOLD : Color.ORANGERED);
        gc.fillRoundRect(x, y, width * healthRatio, height, 6, 6);
        gc.setStroke(Color.LIGHTGRAY);
        gc.setLineWidth(1);
        gc.strokeRoundRect(x, y, width, height, 6, 6);
    }

    private void drawSprintBar(GraphicsContext gc, Triangle triangle) {
        double x = 20;
        double y = 62;
        double width = 200;
        double height = 12;

        gc.setFill(Color.LIGHTGRAY);
        gc.fillText("SPRINT", x, y + height - 1);
        gc.setFill(Color.rgb(25, 34, 48, 0.95));
        gc.fillRoundRect(x + 50, y, width - 50, height, 6, 6);
        gc.setFill(triangle.isSprinting() ? Color.CYAN : Color.DODGERBLUE);
        gc.fillRoundRect(x + 50, y, (width - 50) * triangle.getSprintEnergyRatio(), height, 6, 6);
        gc.setStroke(Color.LIGHTGRAY);
        gc.setLineWidth(1);
        gc.strokeRoundRect(x + 50, y, width - 50, height, 6, 6);
    }

    private void drawShipSprintEffect(GraphicsContext gc, Triangle triangle, double time) {
        gc.clearRect(0, 0, win.window_width, win.window_height);
        if (gameOver || !triangle.isSprinting()) return;

        double pulse = 0.65 + 0.35 * Math.sin(time * 18);
        gc.save();
        gc.translate(win.window_width / 2.0, win.window_height / 2.0);
        gc.rotate(triangle.getRotate());
        gc.scale(zoom, zoom);
        gc.translate(-25, -25);

        gc.beginPath();
        gc.moveTo(0, 0);
        gc.lineTo(25, 50);
        gc.lineTo(50, 0);
        gc.closePath();
        gc.clip();

        gc.setLineCap(StrokeLineCap.ROUND);
        gc.setStroke(Color.rgb(30, 190, 255, 0.35 * pulse));
        gc.setLineWidth(6);
        gc.strokeLine(25, 7, 25, 43);
        gc.setStroke(Color.rgb(220, 250, 255, 0.9 * pulse));
        gc.setLineWidth(1.8);
        gc.strokeLine(25, 7, 25, 43);

        for (int i = 0; i < 3; i++) {
            double y = 8 + (time * 28 + i * 11) % 32;
            double halfWidth = (50 - y) / 2.0 - 3;
            gc.setStroke(Color.rgb(175, 240, 255, 0.8 * pulse));
            gc.setLineWidth(2.2);
            gc.strokeLine(25 - halfWidth, y, 25 + halfWidth, y);
        }

        gc.restore();
    }

    private void drawStars(GraphicsContext gc, double cameraX, double cameraY, double time) {
        double halfVisibleWidth = win.window_width / (2.0 * zoom);
        double halfVisibleHeight = win.window_height / (2.0 * zoom);
        double left = win.window_width / 2.0 - halfVisibleWidth;
        double right = win.window_width / 2.0 + halfVisibleWidth;
        double top = win.window_height / 2.0 - halfVisibleHeight;
        double bottom = win.window_height / 2.0 + halfVisibleHeight;

        for (Star star : stars) {
            double baseX = wrap(star.x - cameraX * STAR_PARALLAX, win.window_width);
            double baseY = wrap(star.y - cameraY * STAR_PARALLAX, win.window_height);
            int firstTileX = (int) Math.floor((left - baseX) / win.window_width);
            int lastTileX = (int) Math.ceil((right - baseX) / win.window_width);
            int firstTileY = (int) Math.floor((top - baseY) / win.window_height);
            int lastTileY = (int) Math.ceil((bottom - baseY) / win.window_height);

            double twinkle = 0.7 + 0.3 * Math.sin(time * star.twinkleSpeed + star.phase);
            int brightness = (int) (star.brightness * twinkle);
            gc.setFill(Color.rgb(brightness, brightness, Math.min(255, brightness + 35)));

            for (int tileX = firstTileX; tileX <= lastTileX; tileX++) {
                for (int tileY = firstTileY; tileY <= lastTileY; tileY++) {
                    double x = baseX + tileX * win.window_width;
                    double y = baseY + tileY * win.window_height;
                    gc.fillOval(x, y, star.radius * 2.0, star.radius * 2.0);
                }
            }
        }
    }

    private void drawGrid(GraphicsContext gc, Triangle triangle) {
        double playerX = triangle.getWorldX() + 25.0;
        double playerY = triangle.getWorldY() + 25.0;
        double visibleHalfWidth = win.window_width / (2.0 * zoom);
        double visibleHalfHeight = win.window_height / (2.0 * zoom);
        double leftWorld = playerX - visibleHalfWidth;
        double rightWorld = playerX + visibleHalfWidth;
        double topWorld = playerY - visibleHalfHeight;
        double bottomWorld = playerY + visibleHalfHeight;

        gc.setStroke(Color.rgb(28, 42, 72, 0.45));
        gc.setLineWidth(1.0 / zoom);

        double firstX = Math.floor(leftWorld / GRID_SPACING) * GRID_SPACING;
        for (double worldX = firstX; worldX <= rightWorld; worldX += GRID_SPACING) {
            double screenX = worldX - (playerX - win.window_width / 2.0);
            gc.strokeLine(screenX, 0, screenX, win.window_height);
        }

        double firstY = Math.floor(topWorld / GRID_SPACING) * GRID_SPACING;
        for (double worldY = firstY; worldY <= bottomWorld; worldY += GRID_SPACING) {
            double screenY = worldY - (playerY - win.window_height / 2.0);
            gc.strokeLine(0, screenY, win.window_width, screenY);
        }
    }

    private Star[] createStars() {
        Random random = new Random(42);
        Star[] result = new Star[220];
        for (int i = 0; i < result.length; i++) {
            result[i] = new Star(

                    random.nextDouble() * win.window_width,
                    random.nextDouble() * win.window_height,
                    0.6 + random.nextDouble() * 1.4,

                    110 + random.nextInt(146),
                    0.5 + random.nextDouble() * 2.0,

                    random.nextDouble() * Math.PI * 2.0);
        }
        return result;
    }

    private double wrap(double value, double size) {
        return (value % size + size) % size;
    }

    private static final class Star {
        private final double x;
        private final double y;

        private final double radius;
        private final int brightness;

        private final double twinkleSpeed;
        private final double phase;

        private Star(double x, double y, double radius, int brightness, double twinkleSpeed, double phase) {
            this.x = x;
            this.y = y;

            this.radius = radius;
            this.brightness = brightness;

            this.twinkleSpeed = twinkleSpeed;
            this.phase = phase;
        }
    }

    private static final class PlayerBullet {
				private static final double SPEED = 720.0;   
        private static final double RADIUS = 6.0;

        private double x;
        private double y;
        private double vx;
        private double vy;
        private final Enemy target;
        private double life = 3.0f;

        private PlayerBullet(double x, double y, Enemy target, double vx, double vy) {
            this.x = x;
            this.y = y;
            this.target = target;
            this.vx = vx;
            this.vy = vy;
        }
    }

    @Override
    public void stop() {
        if (audio != null) audio.updateBoost(false, 0.0);
        if (backgroundMusic != null) {
            backgroundMusic.stop();
            backgroundMusic.dispose();
            backgroundMusic = null;
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}

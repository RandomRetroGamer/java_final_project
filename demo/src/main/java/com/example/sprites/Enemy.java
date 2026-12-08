package com.example.sprites;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

// Base class for all enemies, holds movement, shooting, health, and collision
// The subclasses will choose their stats using the constructor and also their shape/color
public abstract class Enemy {
	private enum State { WANDER, CHASE, STRAFE, RETREAT }

	protected static final double FPS = 60.0;

	private static final double DETECT_RANGE = 700;
	private static final double SHOOT_RANGE = 550;
	private static final double AIM_SPREAD = 0.06;            
	private static final double AVOIDANCE_MARGIN = 55;
	private static final double ACCEL = 0.12 * FPS * FPS;     
	private static final double FRICTION = 0.96;              

	protected final double radius;
	private final double maxSpeed;       
	private final double preferredDist;
	private final double tooClose;
	private final double fireInterval;   

	private double x, y, vx, vy;
	private int health;

	private State state = State.WANDER;
	private double wanderX, wanderY;
	private int strafeDir = 1;
	private double strafeTimer = 0;      
	private double fireTimer;            

	private final Random rng = new Random();
	private final List<Bullet> bullets = new ArrayList<>();

	/**
	* @param baseHealth    health at wave 1
	* @param healthPerWave extra health gained each wave after the first
	* @param maxSpeed      top speed 
	* @param preferredDist distance the enemy tries to keep from the player
	* @param fireInterval  base seconds between shots
	*/

	 protected Enemy(double x, double y, int wave, int baseHealth, double healthPerWave,
            double radius, double maxSpeed, double preferredDist, double fireInterval) {
        this.x = x;
        this.y = y;
        this.health = (int) Math.ceil(baseHealth + (wave - 1) * healthPerWave);
        this.radius = radius;
        this.maxSpeed = maxSpeed;
        this.preferredDist = preferredDist;
        this.tooClose = preferredDist * 0.625;
        this.fireInterval = fireInterval;
        this.fireTimer = 0.5 + rng.nextDouble() * fireInterval;
        pickWanderTarget();
    }

    // ---- hooks that each subclass must provide ----

    protected abstract Color getBodyColor();

    /** Fill and stroke the enemy's shape centered at screen position (sx, sy). */
    protected abstract void drawBody(GraphicsContext gc, double sx, double sy);

    // ---- shared helpers for subclasses ----

    protected void drawRegularPolygon(GraphicsContext gc, double sx, double sy,
            int sides, double rotation, double size) {
        double[] px = new double[sides];
        double[] py = new double[sides];
        for (int i = 0; i < sides; i++) {
            double a = rotation + 2 * Math.PI * i / sides;
            px[i] = sx + Math.cos(a) * size;
            py[i] = sy + Math.sin(a) * size;
        }
        gc.fillPolygon(px, py, sides);
        gc.strokePolygon(px, py, sides);
    }

    // ---- shared behavior ----

    public boolean update(double px, double py, double pvx, double pvy, double dt,
            List<Enemy> others, List<Asteroid> asteroids) {
        double dx = px - x, dy = py - y;
        double dist = Math.hypot(dx, dy);

        chooseState(dist);

        double dirX = 0, dirY = 0;
        double nx = dist > 0 ? dx / dist : 0;
        double ny = dist > 0 ? dy / dist : 0;

        switch (state) {
            case WANDER -> {
                double wx = wanderX - x, wy = wanderY - y;
                double wd = Math.hypot(wx, wy);
                if (wd < 40) pickWanderTarget();
                else { dirX = wx / wd; dirY = wy / wd; }
            }
            case CHASE -> { dirX = nx; dirY = ny; }
            case RETREAT -> { dirX = -nx; dirY = -ny; }
            case STRAFE -> {
                strafeTimer -= dt;
                if (strafeTimer <= 0) {
                    strafeTimer = 1.5 + rng.nextDouble() * 2.0;
                    if (rng.nextDouble() < 0.5) strafeDir = -strafeDir;
                }
                double radial = (dist - preferredDist) / preferredDist;
                dirX = -ny * strafeDir + nx * radial;
                dirY =  nx * strafeDir + ny * radial;
            }
        }

        for (Enemy o : others) {
            if (o == this) continue;
            double sx = x - o.x, sy = y - o.y;
            double sd = Math.hypot(sx, sy);
            if (sd > 0 && sd < radius * 4) {
                dirX += (sx / sd) * 0.8;
                dirY += (sy / sd) * 0.8;
            }
        }

        for (Asteroid asteroid : asteroids) {
            double sx = x - asteroid.getX();
            double sy = y - asteroid.getY();
            double sd = Math.hypot(sx, sy);
            double avoidanceDistance = asteroid.getRadius() + radius + AVOIDANCE_MARGIN;
            if (sd > 0 && sd < avoidanceDistance) {
                double strength = (avoidanceDistance - sd) / avoidanceDistance;
                dirX += (sx / sd) * strength * 2.5;
                dirY += (sy / sd) * strength * 2.5;
            }
        }

        double len = Math.hypot(dirX, dirY);
        if (len > 0) {
            vx += (dirX / len) * ACCEL * dt;
            vy += (dirY / len) * ACCEL * dt;
        }

        double speed = Math.hypot(vx, vy);
        if (speed > maxSpeed) {
            vx = vx / speed * maxSpeed;
            vy = vy / speed * maxSpeed;
        }
        x += vx * dt;
        y += vy * dt;
        resolveAsteroidCollisions(asteroids);

        double damping = Math.pow(FRICTION, dt * FPS);
        vx *= damping;
        vy *= damping;

        // shooting
        if (fireTimer > 0) fireTimer -= dt;
        boolean fired = state != State.WANDER && dist < SHOOT_RANGE && fireTimer <= 0;
        if (fired) {
            shoot(px, py, pvx, pvy);
            fireTimer = fireInterval + rng.nextDouble() * (20 / FPS);
        }

        updateBullets(dt, asteroids);
        return fired;
    }

    private void chooseState(double dist) {
        if (dist > DETECT_RANGE) state = State.WANDER;
        else if (dist > preferredDist + 80) state = State.CHASE;
        else if (dist < tooClose) state = State.RETREAT;
        else state = State.STRAFE;
    }

    private void pickWanderTarget() {
        double angle = rng.nextDouble() * Math.PI * 2;
        double d = 150 + rng.nextDouble() * 300;
        wanderX = x + Math.cos(angle) * d;
        wanderY = y + Math.sin(angle) * d;
    }

    private void shoot(double px, double py, double pvx, double pvy) {
        double bulletSpeed = Bullet.SPEED;
        double dx = px - x, dy = py - y;

        double a = pvx * pvx + pvy * pvy - bulletSpeed * bulletSpeed;
        double b = 2 * (dx * pvx + dy * pvy);
        double c = dx * dx + dy * dy;
        double t = 0;

        if (Math.abs(a) < 1e-6) {
            if (Math.abs(b) > 1e-6) t = Math.max(0, -c / b);
        } else {
            double disc = b * b - 4 * a * c;
            if (disc >= 0) {
                double sq = Math.sqrt(disc);
                double t1 = (-b - sq) / (2 * a);
                double t2 = (-b + sq) / (2 * a);
                t = Math.min(t1 > 0 ? t1 : Double.MAX_VALUE, t2 > 0 ? t2 : Double.MAX_VALUE);
                if (t == Double.MAX_VALUE) t = 0;
            }
        }

        double aimX = px + pvx * t;
        double aimY = py + pvy * t;
        double angle = Math.atan2(aimY - y, aimX - x) + (rng.nextDouble() - 0.5) * 2 * AIM_SPREAD;

        bullets.add(new Bullet(x, y, Math.cos(angle) * bulletSpeed, Math.sin(angle) * bulletSpeed));
    }

    private void resolveAsteroidCollisions(List<Asteroid> asteroids) {
        for (Asteroid asteroid : asteroids) {
            double dx = x - asteroid.getX();
            double dy = y - asteroid.getY();
            double distance = Math.hypot(dx, dy);
            double minimumDistance = radius + asteroid.getRadius();
            if (distance >= minimumDistance) continue;

            if (distance < 1e-6) {
                dx = 1;
                dy = 0;
                distance = 1;
            }

            double normalX = dx / distance;
            double normalY = dy / distance;
            double correction = minimumDistance - distance;
            x += normalX * correction;
            y += normalY * correction;

            double inwardSpeed = vx * normalX + vy * normalY;
            if (inwardSpeed < 0) {
                vx -= inwardSpeed * normalX;
                vy -= inwardSpeed * normalY;
            }
        }
    }

    private void updateBullets(double dt, List<Asteroid> asteroids) {
        Iterator<Bullet> it = bullets.iterator();
        while (it.hasNext()) {
            Bullet b = it.next();
            double previousX = b.x;
            double previousY = b.y;
            b.update(dt);
            boolean blocked = false;
            for (Asteroid asteroid : asteroids) {
                if (asteroid.blocksSegment(previousX, previousY, b.x, b.y, Bullet.RADIUS)) {
                    blocked = true;
                    break;
                }
            }
            if (blocked || b.life <= 0) it.remove();
        }
    }

    public int checkBulletHits(double px, double py, double playerRadius) {
        int hits = 0;
        Iterator<Bullet> it = bullets.iterator();
        while (it.hasNext()) {
            Bullet b = it.next();
            if (Math.hypot(b.x - px, b.y - py) < playerRadius + Bullet.RADIUS) {
                hits++;
                it.remove();
            }
        }
        return hits;
    }

    public void draw(GraphicsContext gc, double cameraX, double cameraY, boolean targeted) {
        double sx = x - cameraX;
        double sy = y - cameraY;

        gc.setFill(Color.ORANGERED);
        for (Bullet b : bullets) {
            gc.fillOval(b.x - cameraX - Bullet.RADIUS, b.y - cameraY - Bullet.RADIUS,
                    Bullet.RADIUS * 2, Bullet.RADIUS * 2);
        }

        boolean charging = fireTimer < 10 / FPS && state != State.WANDER;
        gc.setFill(charging ? Color.WHITE : getBodyColor());
        gc.setStroke(getBodyColor().darker());
        gc.setLineWidth(2);
        drawBody(gc, sx, sy);

        if (targeted) {
            gc.setStroke(Color.LIME);
            gc.setLineWidth(3);
            gc.strokeOval(sx - radius - 8, sy - radius - 8, (radius + 8) * 2, (radius + 8) * 2);
            gc.strokeLine(sx - 26, sy, sx - 20, sy);
            gc.strokeLine(sx + 20, sy, sx + 26, sy);
            gc.strokeLine(sx, sy - 26, sx, sy - 20);
            gc.strokeLine(sx, sy + 20, sx, sy + 26);
        }
    }

    public double getX() { return x; }
    public double getY() { return y; }
    public double getRadius() { return radius; }
    public boolean isDead() { return health <= 0; }
    public void damage(int amount) { health -= amount; }

    private static final class Bullet {
			static final double SPEED = 8.0 * FPS;   // px/s
			static final double RADIUS = 4.0;

			double x, y, vx, vy;
			double life = 280 / FPS;                 // seconds

			Bullet(double x, double y, double vx, double vy) {
					this.x = x; this.y = y; this.vx = vx; this.vy = vy;
			}

			void update(double dt) {
					x += vx * dt;
					y += vy * dt;
					life -= dt;
			}
   }
}

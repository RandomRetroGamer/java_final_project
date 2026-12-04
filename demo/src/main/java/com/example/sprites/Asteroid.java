package com.example.sprites;

import java.util.Random;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

public final class Asteroid {

    private static final Color[] COLORS = {
        Color.rgb(91, 113, 132),
        Color.rgb(143, 91, 70),
        Color.rgb(105, 127, 88),
        Color.rgb(126, 99, 143),
        Color.rgb(157, 132, 83),
        Color.rgb(93, 139, 135)
    };

    private final double x;
    private final double y;
    private final double radius;
    private final double[] verticesX;
    private final double[] verticesY;
    private final Color color;

    public Asteroid(double x, double y, double radius, Random random) {
        this.x = x;
        this.y = y;
        this.radius = radius;
        color = COLORS[random.nextInt(COLORS.length)];

        int vertexCount = 8 + random.nextInt(5);
        verticesX = new double[vertexCount];
        verticesY = new double[vertexCount];
        for (int i = 0; i < vertexCount; i++) {
            double angle = 2 * Math.PI * i / vertexCount;
            double vertexRadius = radius * (0.78 + random.nextDouble() * 0.22);
            verticesX[i] = Math.cos(angle) * vertexRadius;
            verticesY[i] = Math.sin(angle) * vertexRadius;
        }
    }

    public void draw(GraphicsContext gc, double cameraX, double cameraY) {
        double screenX = x - cameraX;
        double screenY = y - cameraY;

        gc.beginPath();
        gc.moveTo(screenX + verticesX[0], screenY + verticesY[0]);
        for (int i = 1; i < verticesX.length; i++) {
            gc.lineTo(screenX + verticesX[i], screenY + verticesY[i]);
        }
        gc.closePath();
        gc.setFill(color);
        gc.fill();
        gc.setStroke(color.brighter());
        gc.setLineWidth(2);
        gc.stroke();

        gc.setFill(color.darker());
        gc.fillOval(screenX - radius * 0.42, screenY - radius * 0.25,
                radius * 0.28, radius * 0.22);
        gc.fillOval(screenX + radius * 0.12, screenY + radius * 0.08,
                radius * 0.2, radius * 0.16);
    }

    public boolean blocksSegment(double x1, double y1, double x2, double y2, double padding) {
        double segmentX = x2 - x1;
        double segmentY = y2 - y1;
        double segmentLengthSquared = segmentX * segmentX + segmentY * segmentY;
        double closestT = 0;
        if (segmentLengthSquared > 0) {
            closestT = ((x - x1) * segmentX + (y - y1) * segmentY) / segmentLengthSquared;
            closestT = Math.max(0, Math.min(1, closestT));
        }

        double closestX = x1 + closestT * segmentX;
        double closestY = y1 + closestT * segmentY;
        return Math.hypot(x - closestX, y - closestY) <= radius + padding;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public double getRadius() {
        return radius;
    }
}

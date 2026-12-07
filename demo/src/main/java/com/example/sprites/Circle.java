package com.example.sprites;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

public class Circle extends Enemy {

    public Circle(double x, double y, int wave) {
        //        base hp, hp/wave, radius, speed,     preferred dist, fire interval
        super(x, y, wave, 1, 1.0, 18, 2.2 * FPS, 320, 220 / FPS);
    }

    @Override
    protected Color getBodyColor() {
        return Color.CRIMSON;
    }

    @Override
    protected void drawBody(GraphicsContext gc, double sx, double sy) {
        double r = getRadius();
        gc.fillOval(sx - r, sy - r, r * 2, r * 2);
        gc.strokeOval(sx - r, sy - r, r * 2, r * 2);
    }
}

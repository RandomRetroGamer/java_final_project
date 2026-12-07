package com.example.sprites;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

public class Octagon extends Enemy {

    public Octagon(double x, double y, int wave) {
        super(x, y, wave, 10, 2.5, 34, 1.3 * FPS, 420, 240 / FPS);
    }

    @Override
    protected Color getBodyColor() {
        return Color.DARKCYAN;
    }

    @Override
    protected void drawBody(GraphicsContext gc, double sx, double sy) {
        drawRegularPolygon(gc, sx, sy, 8, Math.PI / 8, getRadius());
    }
}

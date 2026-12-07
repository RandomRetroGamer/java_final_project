package com.example.sprites;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

public class Hexagon extends Enemy {

    public Hexagon(double x, double y, int wave) {
        super(x, y, wave, 5, 1.5, 24, 1.9 * FPS, 360, 180 / FPS);
    }

    @Override
    protected Color getBodyColor() {
        return Color.MEDIUMPURPLE;
    }

    @Override
    protected void drawBody(GraphicsContext gc, double sx, double sy) {
        drawRegularPolygon(gc, sx, sy, 6, Math.PI / 6, getRadius());
    }
}

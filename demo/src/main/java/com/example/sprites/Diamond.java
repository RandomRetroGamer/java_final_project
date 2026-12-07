package com.example.sprites;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

public class Diamond extends Enemy {

    public Diamond(double x, double y, int wave) {
        super(x, y, wave, 3, 1.0, 20, 2.6 * FPS, 280, 150 / FPS);
    }

    @Override
    protected Color getBodyColor() {
        return Color.ORANGE;
    }

    @Override
    protected void drawBody(GraphicsContext gc, double sx, double sy) {
        // A 4-sided polygon with vertices on the axes is a diamond
        drawRegularPolygon(gc, sx, sy, 4, 0, getRadius() * 1.15);
    }
}

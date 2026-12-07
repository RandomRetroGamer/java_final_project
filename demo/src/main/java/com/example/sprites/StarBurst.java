package com.example.sprites;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

public class StarBurst extends Enemy {

    public StarBurst(double x, double y, int wave) {
        super(x, y, wave, 7, 2.0, 26, 1.6 * FPS, 380, 120 / FPS);
    }

    @Override
    protected Color getBodyColor() {
        return Color.GOLD;
    }

    @Override
    protected void drawBody(GraphicsContext gc, double sx, double sy) {
        int points = 5;
        int vertices = points * 2;
        double outer = getRadius();
        double inner = outer * 0.45;
        double[] xs = new double[vertices];
        double[] ys = new double[vertices];
        for (int i = 0; i < vertices; i++) {
            double r = (i % 2 == 0) ? outer : inner;
            double a = -Math.PI / 2 + i * Math.PI / points;   // point straight up
            xs[i] = sx + Math.cos(a) * r;
            ys[i] = sy + Math.sin(a) * r;
        }
        gc.fillPolygon(xs, ys, vertices);
        gc.strokePolygon(xs, ys, vertices);
    }
}

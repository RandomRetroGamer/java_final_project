package com.example;

import java.util.Objects;
import javafx.scene.media.AudioClip;

final class GameAudio {
    private final AudioClip playerShot = load("player-shot.wav");
    private final AudioClip enemyShot = load("enemy-shot.wav");
    private final AudioClip enemyKilled = load("enemy-killed.wav");

    private final AudioClip playerBoost = load("player-boost.wav");
    private boolean boostPlaying;

    GameAudio() {
        playerBoost.setCycleCount(AudioClip.INDEFINITE);
    }

    void updateBoost(boolean sprinting, double energyRatio) {
        // A depleted meter can recover and spend a tiny amount on alternating frames.
        double minimumEnergy = boostPlaying ? 0.0 : 0.02;
        boolean shouldPlay = sprinting && energyRatio > minimumEnergy;
        if (shouldPlay == boostPlaying) return;

        boostPlaying = shouldPlay;
        if (shouldPlay) {
            playerBoost.play(0.55);
        } else {
            playerBoost.stop();
        }
    }

    void playPlayerShot() {
        playerShot.play(0.35);
    }

    void playEnemyShot() {
        enemyShot.play(0.18);
    }

    void playEnemyKilled() {
        enemyKilled.play(0.45);
    }

    private static AudioClip load(String name) {
        String path = "/com/example/sfx/" + name;
        var url = Objects.requireNonNull(
                GameAudio.class.getResource(path), "Missing sound file " + path);
        return new AudioClip(url.toExternalForm());
    }
}

# java_final_project

## Requirements

- Java 25 (JDK), with JavaFX 25.0.5 supplied by Maven.
- Maven 3.9 or newer.

## Build and run

From the `demo` directory:

```shell
mvn clean test-compile
mvn test
mvn javafx:run
```

The JavaFX application needs a graphical desktop session to run.

Use **W**, **A**, **S**, and **D** to move the triangle up, left, down, and right.
Hold **Shift** while moving to sprint. Sprint energy is limited and regenerates
when you are not sprinting; the meter below the health bar shows your remaining
energy. Animated blue streaks appear on the ship while sprinting.
The nearest enemy is targeted when the game starts. Use **Q** and **E** to cycle
targets, then press or hold **Space** to shoot at the selected enemy. The selected
enemy is marked with a green reticle.
Use the mouse scroll wheel to zoom the map and player in or out.
Colorful asteroids are spaced throughout the map; they block movement and shots,
and can be used as cover.
The player starts with 100 health. Circle enemies deal 5 damage per hit, and
the player gets brief invulnerability after taking damage. Clear each wave to
start the next one; each wave adds three enemies and gives them one additional
hit point. Restart with **R** after the ship is destroyed.
Background music is "Nebula" by The Grey Room / Density & Time from the
YouTube Audio Library. Its license allows use in integrated content but
prohibits distributing the music file separately.
eq. Additional background music includes "Tense Drive" by Beardalaxy, "Warp Drive" and "Singularity (Action)" by Vitalezzz, and "Ending" from 5 Chiptunes (Action) by Juhani Junkala (SubspaceAudio), all obtained from OpenGameArt and licensed under Creative Commons Zero (CC0 1.0), which allows unrestricted use, modification, and redistribution without requiring attribution.

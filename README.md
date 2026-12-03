# ThornsRod

Paper plugin for Minecraft 1.21.11 (Java 21).

## Usage
- `/thornsrod rod` gives you the Thorns Rod.
- Right-click a player with the rod (crosshair aimed at them, up to 100 blocks, not through blocks) to toggle Thorns damage every second.
- Right-click the same player again to turn it off.
- Hard whitelist: only the players listed in `ALLOWED` in `ThornsRod.java` can use it.

## Build
`mvn package` produces `target/ThornsRod.jar`. Put it into your server's `plugins` folder.

package io.aetherkeep.core;

import io.aetherkeep.entity.EnemyType;

import java.util.ArrayList;
import java.util.List;

/**
 * Generates deterministic, escalating wave compositions.
 */
public final class WaveDirector {
    public record SpawnEntry(EnemyType type, int spawnIndex, double delay) {}

    private WaveDirector() {}

    public static List<SpawnEntry> buildWave(int wave, int numSpawns) {
        List<SpawnEntry> entries = new ArrayList<>();
        int count = 7 + wave * 3;
        int spawns = Math.max(1, numSpawns);

        for (int i = 0; i < count; i++) {
            EnemyType type;
            if (wave >= 3 && i % 6 == 5) {
                type = EnemyType.WARDEN;
            } else if (wave >= 2 && i % 4 == 3) {
                type = EnemyType.BRUTE;
            } else if (i % 3 == 0) {
                type = EnemyType.SWARM;
            } else {
                type = EnemyType.SCOUT;
            }
            double delay = type == EnemyType.SWARM ? 0.42 : (type == EnemyType.WARDEN ? 1.15 : 0.72);
            entries.add(new SpawnEntry(type, i % spawns, delay));
        }
        return entries;
    }
}

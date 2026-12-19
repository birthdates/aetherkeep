package io.aetherkeep.entity;

import io.aetherkeep.map.GridPos;

import java.util.List;

public final class Enemy {
    public final int id;
    public final EnemyType type;
    public double x;
    public double y;
    public double hp;
    public final double maxHp;
    public double slowTimer = 0.0;
    public double slowFactor = 0.0;
    public double progress = 0.0;
    public int pathIndex = 0;
    public List<GridPos> path;
    public boolean alive = true;
    public boolean reachedNexus = false;

    public Enemy(int id, EnemyType type, int wave, GridPos spawn, List<GridPos> path) {
        this.id = id;
        this.type = type;
        this.x = spawn.x() + 0.5;
        this.y = spawn.y() + 0.5;
        double scale = 1.0 + (wave - 1) * 0.28 + Math.max(0, wave - 5) * 0.14;
        this.maxHp = Math.round(type.baseHp * scale);
        this.hp = this.maxHp;
        this.path = path;
    }

    public double effectiveSpeed() {
        double mult = slowTimer > 0 ? (1.0 - slowFactor) : 1.0;
        return Math.max(0.35, type.baseSpeed * mult);
    }

    public void applyDamage(double raw) {
        double dmg = Math.max(2.0, raw - type.armor);
        hp -= dmg;
        if (hp <= 0) {
            hp = 0;
            alive = false;
        }
    }

    public void applySlow(double factor, double duration) {
        this.slowFactor = Math.max(this.slowFactor, factor);
        this.slowTimer = Math.max(this.slowTimer, duration);
    }
}

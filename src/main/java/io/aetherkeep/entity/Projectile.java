package io.aetherkeep.entity;

public final class Projectile {
    public final int id;
    public final TowerType sourceType;
    public double x;
    public double y;
    public double targetX;
    public double targetY;
    public final int targetId;
    public final double speed;
    public final double damage;
    public final double splashRadius;
    public final double slowFactor;
    public final String color;
    public boolean alive = true;

    public Projectile(int id, TowerType sourceType, double x, double y, double targetX, double targetY,
                      int targetId, double speed, double damage, double splashRadius, double slowFactor, String color) {
        this.id = id;
        this.sourceType = sourceType;
        this.x = x;
        this.y = y;
        this.targetX = targetX;
        this.targetY = targetY;
        this.targetId = targetId;
        this.speed = speed;
        this.damage = damage;
        this.splashRadius = splashRadius;
        this.slowFactor = slowFactor;
        this.color = color;
    }
}

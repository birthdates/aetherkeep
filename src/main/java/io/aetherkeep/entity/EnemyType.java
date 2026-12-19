package io.aetherkeep.entity;

public enum EnemyType {
    SCOUT("Scout", 55, 2.35, 12, 1, "#f472b6", 0.26, 0.0),
    BRUTE("Iron Brute", 190, 1.15, 24, 2, "#f87171", 0.36, 4.0),
    SWARM("Skitter", 32, 2.95, 7, 1, "#fbbf24", 0.20, 0.0),
    WARDEN("Aether Warden", 560, 0.95, 65, 5, "#a78bfa", 0.44, 8.0);

    public final String displayName;
    public final double baseHp;
    public final double baseSpeed;
    public final int reward;
    public final int lifeCost;
    public final String color;
    public final double radius;
    public final double armor;

    EnemyType(String displayName, double baseHp, double baseSpeed, int reward,
              int lifeCost, String color, double radius, double armor) {
        this.displayName = displayName;
        this.baseHp = baseHp;
        this.baseSpeed = baseSpeed;
        this.reward = reward;
        this.lifeCost = lifeCost;
        this.color = color;
        this.radius = radius;
        this.armor = armor;
    }
}

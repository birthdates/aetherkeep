package io.aetherkeep.entity;

/**
 * Archetypes of buildable towers and Aether conduit relays.
 */
public enum TowerType {
    PULSE("Pulse Turret", 55, 18, 3.2, 1.8, 0.0, 0.0, 0, "#38bdf8", "Fast kinetic bolt turret"),
    CRYO("Cryo Spire", 75, 11, 2.9, 1.2, 0.0, 0.45, 0, "#67e8f9", "Slows enemies in frost beam"),
    ARC("Arc Tesla", 110, 28, 3.0, 0.95, 0.0, 0.0, 3, "#c084fc", "Chains lightning to 3 targets"),
    MORTAR("Mortar Battery", 130, 52, 4.4, 0.55, 1.6, 0.0, 0, "#fb923c", "Heavy long-range splash shell"),
    RELAY("Aether Relay", 45, 0, 4.5, 0.0, 0.0, 0.0, 0, "#34d399", "Extends Aether power network");

    public final String displayName;
    public final int cost;
    public final double baseDamage;
    public final double baseRange;
    public final double baseFireRate; // shots per second
    public final double splashRadius;
    public final double slowFactor;
    public final int chainCount;
    public final String color;
    public final String description;

    TowerType(String displayName, int cost, double baseDamage, double baseRange,
              double baseFireRate, double splashRadius, double slowFactor,
              int chainCount, String color, String description) {
        this.displayName = displayName;
        this.cost = cost;
        this.baseDamage = baseDamage;
        this.baseRange = baseRange;
        this.baseFireRate = baseFireRate;
        this.splashRadius = splashRadius;
        this.slowFactor = slowFactor;
        this.chainCount = chainCount;
        this.color = color;
        this.description = description;
    }

    public static TowerType fromString(String s) {
        if (s == null) return PULSE;
        return switch (s.toUpperCase()) {
            case "CRYO" -> CRYO;
            case "ARC" -> ARC;
            case "MORTAR" -> MORTAR;
            case "RELAY" -> RELAY;
            default -> PULSE;
        };
    }
}

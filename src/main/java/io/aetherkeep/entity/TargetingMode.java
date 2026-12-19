package io.aetherkeep.entity;

public enum TargetingMode {
    FIRST,
    STRONGEST,
    CLOSEST,
    LOWEST_HP;

    public static TargetingMode fromString(String s) {
        if (s == null) return FIRST;
        return switch (s.toUpperCase()) {
            case "STRONGEST" -> STRONGEST;
            case "CLOSEST" -> CLOSEST;
            case "LOWEST_HP" -> LOWEST_HP;
            default -> FIRST;
        };
    }
}

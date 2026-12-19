package io.aetherkeep.map;

public record GridPos(int x, int y) {
    public int manhattan(GridPos other) {
        return Math.abs(x - other.x) + Math.abs(y - other.y);
    }

    public double distanceTo(GridPos other) {
        double dx = x - other.x;
        double dy = y - other.y;
        return Math.sqrt(dx * dx + dy * dy);
    }
}

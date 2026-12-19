package io.aetherkeep.entity;

import io.aetherkeep.map.GridPos;

public final class Tower {
    public final int id;
    public final TowerType type;
    public final GridPos pos;
    public int level = 1;
    public int totalInvested;
    public double cooldown = 0.0;
    public double angle = 0.0;
    public boolean powered = false;
    public int kills = 0;
    public double damageDealt = 0.0;
    public TargetingMode targeting = TargetingMode.FIRST;

    public Tower(int id, TowerType type, GridPos pos) {
        this.id = id;
        this.type = type;
        this.pos = pos;
        this.totalInvested = type.cost;
    }

    public double damage() {
        return type.baseDamage * (1.0 + (level - 1) * 0.55);
    }

    public double range() {
        return type.baseRange + (level - 1) * 0.45;
    }

    public double fireRate() {
        double mult = powered ? 1.0 : 0.4;
        return type.baseFireRate * (1.0 + (level - 1) * 0.22) * mult;
    }

    public int upgradeCost() {
        if (level >= 3) return 0;
        return (int) Math.round(type.cost * (level == 1 ? 0.75 : 1.25));
    }

    public int sellValue() {
        return (int) Math.round(totalInvested * 0.7);
    }
}

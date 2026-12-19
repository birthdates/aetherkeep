package io.aetherkeep.core;

import io.aetherkeep.entity.*;
import io.aetherkeep.map.GameMap;
import io.aetherkeep.map.GridPos;
import io.aetherkeep.map.MapCatalog;
import io.aetherkeep.net.AetherGrid;
import io.aetherkeep.path.Pathfinder;
import io.aetherkeep.util.Json;

import java.util.*;

/**
 * Deterministic fixed-timestep simulation engine for AetherKeep.
 */
public final class GameEngine {
    public static final int MAX_WAVES = 15;

    private GameMap map;
    private int gold = 320;
    private int lives = 20;
    private int score = 0;
    private int wave = 0;
    private int nextId = 1;
    private boolean paused = false;
    private double speed = 1.0;
    private String status = "READY"; // READY, ACTIVE, VICTORY, DEFEAT
    private String lastMessage = "Select a tower and click a tile to deploy.";

    private final Map<GridPos, Tower> towers = new LinkedHashMap<>();
    private final List<Enemy> enemies = new ArrayList<>();
    private final List<Projectile> projectiles = new ArrayList<>();
    private final List<Map<String, Object>> fx = new ArrayList<>();
    private final Deque<WaveDirector.SpawnEntry> spawnQueue = new ArrayDeque<>();
    private double spawnTimer = 0.0;
    private double simTime = 0.0;
    private List<List<GridPos>> previewPaths = new ArrayList<>();
    private List<AetherGrid.ConduitLink> conduitLinks = new ArrayList<>();

    public GameEngine(GameMap map, boolean demoMode) {
        reset(map, demoMode);
    }

    public synchronized void reset(GameMap newMap, boolean demoMode) {
        this.map = newMap;
        this.gold = 340;
        this.lives = 20;
        this.score = 0;
        this.wave = 0;
        this.nextId = 1;
        this.paused = false;
        this.speed = 1.0;
        this.status = "READY";
        this.towers.clear();
        this.enemies.clear();
        this.projectiles.clear();
        this.fx.clear();
        this.spawnQueue.clear();
        this.spawnTimer = 0.0;
        this.simTime = 0.0;
        this.lastMessage = "Arena loaded: " + newMap.name();

        if (demoMode) {
            seedDemoDefense();
        }
        recomputeNetworkAndPaths();
    }

    private void seedDemoDefense() {
        // Place a tasteful starter formation that showcases Aether relays & combat immediately
        if (map.id().equals("citadel-ridge")) {
            placeInternal(6, 4, TowerType.PULSE);
            placeInternal(9, 4, TowerType.CRYO);
            placeInternal(11, 6, TowerType.ARC);
            placeInternal(15, 5, TowerType.MORTAR);
            placeInternal(8, 7, TowerType.RELAY);
            this.gold = 260;
            this.lastMessage = "Demo formation ready — press Start Wave or add towers!";
        } else {
            List<GridPos> crystals = map.crystals();
            if (!crystals.isEmpty()) {
                GridPos c = crystals.get(0);
                tryPlaceNearby(c.x() + 1, c.y(), TowerType.PULSE);
                tryPlaceNearby(c.x() - 1, c.y(), TowerType.CRYO);
                tryPlaceNearby(c.x(), c.y() + 1, TowerType.RELAY);
            }
            this.gold = 280;
        }
    }

    private void tryPlaceNearby(int x, int y, TowerType type) {
        if (map.isBuildableBase(x, y) && !towers.containsKey(new GridPos(x, y))) {
            placeInternal(x, y, type);
        }
    }

    private void placeInternal(int x, int y, TowerType type) {
        GridPos pos = new GridPos(x, y);
        towers.put(pos, new Tower(nextId++, type, pos));
    }

    public synchronized boolean startWave() {
        if (status.equals("VICTORY") || status.equals("DEFEAT")) return false;
        if (wave >= MAX_WAVES) return false;
        if (!spawnQueue.isEmpty() || !enemies.isEmpty()) {
            lastMessage = "Wave " + wave + " is already in progress.";
            return false;
        }
        wave++;
        status = "ACTIVE";
        spawnQueue.addAll(WaveDirector.buildWave(wave, map.spawns().size()));
        spawnTimer = 0.05;
        lastMessage = "Wave " + wave + " inbound!";
        return true;
    }

    public synchronized boolean placeTower(int x, int y, TowerType type) {
        if (status.equals("VICTORY") || status.equals("DEFEAT")) {
            lastMessage = "Match finished — start a new arena.";
            return false;
        }
        GridPos pos = new GridPos(x, y);
        if (!map.isBuildableBase(x, y)) {
            lastMessage = "Cannot build on that tile.";
            return false;
        }
        if (towers.containsKey(pos)) {
            lastMessage = "Tile already occupied.";
            return false;
        }
        if (gold < type.cost) {
            lastMessage = "Not enough Aether gold (" + type.cost + " needed).";
            return false;
        }
        // Check that placing this tower does not trap any spawn
        Set<GridPos> blocked = new HashSet<>(towers.keySet());
        blocked.add(pos);
        if (!Pathfinder.allSpawnsHavePath(map, blocked)) {
            lastMessage = "Cannot block the last path to the Nexus!";
            return false;
        }
        // Ensure no living enemy is standing on that tile
        for (Enemy e : enemies) {
            if ((int) e.x == x && (int) e.y == y) {
                lastMessage = "Clear enemies from that tile first.";
                return false;
            }
        }
        gold -= type.cost;
        towers.put(pos, new Tower(nextId++, type, pos));
        recomputeNetworkAndPaths();
        rerouteLivingEnemies();
        lastMessage = "Deployed " + type.displayName + " at (" + x + "," + y + ").";
        return true;
    }

    public synchronized boolean upgradeTower(int id) {
        Tower t = findTowerById(id);
        if (t == null) return false;
        int cost = t.upgradeCost();
        if (cost <= 0) {
            lastMessage = t.type.displayName + " is already max level.";
            return false;
        }
        if (gold < cost) {
            lastMessage = "Need " + cost + " gold to upgrade.";
            return false;
        }
        gold -= cost;
        t.level++;
        t.totalInvested += cost;
        lastMessage = "Upgraded " + t.type.displayName + " to Tier " + t.level + ".";
        return true;
    }

    public synchronized boolean sellTower(int id) {
        Tower t = findTowerById(id);
        if (t == null) return false;
        gold += t.sellValue();
        towers.remove(t.pos);
        recomputeNetworkAndPaths();
        rerouteLivingEnemies();
        lastMessage = "Salvaged " + t.type.displayName + " for +" + t.sellValue() + " gold.";
        return true;
    }

    public synchronized boolean setTargeting(int id, TargetingMode mode) {
        Tower t = findTowerById(id);
        if (t == null) return false;
        t.targeting = mode;
        lastMessage = t.type.displayName + " targeting set to " + mode.name() + ".";
        return true;
    }

    public synchronized void setControl(Boolean newPaused, Double newSpeed) {
        if (newPaused != null) this.paused = newPaused;
        if (newSpeed != null) this.speed = Math.max(0.5, Math.min(4.0, newSpeed));
    }

    public synchronized void tick(double rawDt) {
        if (paused || status.equals("VICTORY") || status.equals("DEFEAT")) return;
        double dt = Math.min(0.1, rawDt) * speed;
        simTime += dt;

        // 1. Decay visual FX
        fx.removeIf(item -> {
            double ttl = ((Number) item.get("ttl")).doubleValue() - dt;
            item.put("ttl", ttl);
            return ttl <= 0;
        });

        // 2. Spawn enemies from queue
        if (!spawnQueue.isEmpty()) {
            spawnTimer -= dt;
            while (spawnTimer <= 0 && !spawnQueue.isEmpty()) {
                WaveDirector.SpawnEntry entry = spawnQueue.poll();
                GridPos spawn = map.spawns().get(entry.spawnIndex() % map.spawns().size());
                List<GridPos> path = previewPaths.isEmpty()
                        ? Pathfinder.findPath(map, spawn, map.nexus(), towers.keySet())
                        : previewPaths.get(entry.spawnIndex() % previewPaths.size());
                enemies.add(new Enemy(nextId++, entry.type(), wave, spawn, path));
                spawnTimer += entry.delay();
            }
        }

        // 3. Move enemies
        for (Enemy e : enemies) {
            if (!e.alive) continue;
            if (e.slowTimer > 0) e.slowTimer = Math.max(0, e.slowTimer - dt);
            double move = e.effectiveSpeed() * dt;
            while (move > 0 && e.pathIndex < e.path.size() - 1) {
                GridPos nextTile = e.path.get(e.pathIndex + 1);
                double tx = nextTile.x() + 0.5;
                double ty = nextTile.y() + 0.5;
                double dx = tx - e.x;
                double dy = ty - e.y;
                double dist = Math.hypot(dx, dy);
                if (dist <= move) {
                    e.x = tx;
                    e.y = ty;
                    e.pathIndex++;
                    e.progress += dist;
                    move -= dist;
                } else {
                    e.x += (dx / dist) * move;
                    e.y += (dy / dist) * move;
                    e.progress += move;
                    move = 0;
                }
            }
            if (e.pathIndex >= e.path.size() - 1) {
                e.reachedNexus = true;
                e.alive = false;
                lives = Math.max(0, lives - e.type.lifeCost);
                addFx("leak", e.x, e.y, e.x, e.y, "#f43f5e", 0.45);
                if (lives == 0) {
                    status = "DEFEAT";
                    lastMessage = "The Nexus has fallen on Wave " + wave + ".";
                }
            }
        }

        // 4. Tower firing logic
        for (Tower t : towers.values()) {
            if (t.type == TowerType.RELAY) continue;
            t.cooldown = Math.max(0, t.cooldown - dt);
            if (t.cooldown > 0) continue;
            Enemy target = pickTarget(t);
            if (target == null) continue;

            double tx = t.pos.x() + 0.5;
            double ty = t.pos.y() + 0.5;
            t.angle = Math.atan2(target.y - ty, target.x - tx);
            t.cooldown = 1.0 / t.fireRate();

            if (t.type == TowerType.ARC) {
                fireArcChain(t, target);
            } else {
                double projSpeed = t.type == TowerType.MORTAR ? 6.2 : 11.5;
                projectiles.add(new Projectile(
                        nextId++, t.type, tx, ty, target.x, target.y, target.id,
                        projSpeed, t.damage(), t.type.splashRadius, t.type.slowFactor, t.type.color
                ));
            }
        }

        // 5. Update projectiles
        for (Projectile p : projectiles) {
            if (!p.alive) continue;
            Enemy tracked = findEnemyById(p.targetId);
            if (tracked != null && tracked.alive) {
                p.targetX = tracked.x;
                p.targetY = tracked.y;
            }
            double dx = p.targetX - p.x;
            double dy = p.targetY - p.y;
            double dist = Math.hypot(dx, dy);
            double step = p.speed * dt;
            if (dist <= step || dist < 0.08) {
                resolveImpact(p, tracked);
                p.alive = false;
            } else {
                p.x += (dx / dist) * step;
                p.y += (dy / dist) * step;
            }
        }
        projectiles.removeIf(p -> !p.alive);

        // 6. Collect dead enemies & wave completion
        Iterator<Enemy> it = enemies.iterator();
        while (it.hasNext()) {
            Enemy e = it.next();
            if (!e.alive) {
                if (!e.reachedNexus) {
                    gold += e.type.reward;
                    score += e.type.reward * (10 + wave);
                    addFx("burst", e.x, e.y, e.x, e.y, e.type.color, 0.35);
                }
                it.remove();
            }
        }

        if (status.equals("ACTIVE") && spawnQueue.isEmpty() && enemies.isEmpty()) {
            if (wave >= MAX_WAVES) {
                status = "VICTORY";
                score += lives * 150;
                lastMessage = "Victory! AetherKeep secured after " + MAX_WAVES + " waves.";
            } else {
                int bonus = 25 + wave * 8;
                gold += bonus;
                score += bonus * 5;
                status = "READY";
                lastMessage = "Wave " + wave + " cleared! +" + bonus + " bonus gold.";
            }
        }
    }

    private void fireArcChain(Tower tower, Enemy first) {
        Set<Integer> hitIds = new HashSet<>();
        Enemy current = first;
        double fromX = tower.pos.x() + 0.5;
        double fromY = tower.pos.y() + 0.5;
        double dmg = tower.damage();

        for (int hop = 0; hop < tower.type.chainCount && current != null; hop++) {
            hitIds.add(current.id);
            addFx("beam", fromX, fromY, current.x, current.y, tower.type.color, 0.16);
            current.applyDamage(dmg);
            tower.damageDealt += dmg;
            if (!current.alive) tower.kills++;
            fromX = current.x;
            fromY = current.y;
            dmg *= 0.72;

            Enemy next = null;
            double bestDist = 2.6;
            for (Enemy candidate : enemies) {
                if (!candidate.alive || hitIds.contains(candidate.id)) continue;
                double d = Math.hypot(candidate.x - fromX, candidate.y - fromY);
                if (d < bestDist) {
                    bestDist = d;
                    next = candidate;
                }
            }
            current = next;
        }
    }

    private void resolveImpact(Projectile p, Enemy direct) {
        if (p.splashRadius > 0) {
            addFx("ring", p.targetX, p.targetY, p.targetX, p.targetY, p.color, 0.30);
            for (Enemy e : enemies) {
                if (!e.alive) continue;
                double d = Math.hypot(e.x - p.targetX, e.y - p.targetY);
                if (d <= p.splashRadius) {
                    double falloff = 1.0 - (d / p.splashRadius) * 0.45;
                    e.applyDamage(p.damage * falloff);
                }
            }
        } else if (direct != null && direct.alive) {
            direct.applyDamage(p.damage);
            if (p.slowFactor > 0) {
                direct.applySlow(p.slowFactor, 1.8);
            }
            addFx("spark", p.targetX, p.targetY, p.targetX, p.targetY, p.color, 0.14);
        }
    }

    private void addFx(String kind, double x1, double y1, double x2, double y2, String color, double ttl) {
        if (fx.size() > 140) fx.remove(0);
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("kind", kind);
        item.put("x1", x1);
        item.put("y1", y1);
        item.put("x2", x2);
        item.put("y2", y2);
        item.put("color", color);
        item.put("ttl", ttl);
        item.put("maxTtl", ttl);
        fx.add(item);
    }

    private Enemy pickTarget(Tower t) {
        double cx = t.pos.x() + 0.5;
        double cy = t.pos.y() + 0.5;
        double range = t.range();
        Enemy best = null;
        double bestScore = -Double.MAX_VALUE;

        for (Enemy e : enemies) {
            if (!e.alive) continue;
            double d = Math.hypot(e.x - cx, e.y - cy);
            if (d > range) continue;
            double val = switch (t.targeting) {
                case FIRST -> e.progress;
                case STRONGEST -> e.hp;
                case CLOSEST -> -d;
                case LOWEST_HP -> -e.hp;
            };
            if (val > bestScore) {
                bestScore = val;
                best = e;
            }
        }
        return best;
    }

    private void recomputeNetworkAndPaths() {
        conduitLinks = AetherGrid.recomputePower(map, towers.values());
        previewPaths = new ArrayList<>();
        for (GridPos spawn : map.spawns()) {
            previewPaths.add(Pathfinder.findPath(map, spawn, map.nexus(), towers.keySet()));
        }
    }

    private void rerouteLivingEnemies() {
        for (Enemy e : enemies) {
            if (!e.alive) continue;
            GridPos currentTile = new GridPos((int) Math.floor(e.x), (int) Math.floor(e.y));
            List<GridPos> newPath = Pathfinder.findPath(map, currentTile, map.nexus(), towers.keySet());
            if (!newPath.isEmpty()) {
                e.path = newPath;
                e.pathIndex = 0;
            }
        }
    }

    private Tower findTowerById(int id) {
        for (Tower t : towers.values()) {
            if (t.id == id) return t;
        }
        return null;
    }

    private Enemy findEnemyById(int id) {
        for (Enemy e : enemies) {
            if (e.id == id) return e;
        }
        return null;
    }

    public synchronized GameMap getMap() { return map; }
    public synchronized int getGold() { return gold; }
    public synchronized int getLives() { return lives; }
    public synchronized int getScore() { return score; }
    public synchronized int getWave() { return wave; }
    public synchronized String getStatus() { return status; }
    public synchronized int getTowerCount() { return towers.size(); }
    public synchronized int getEnemyCount() { return enemies.size(); }

    public synchronized Map<String, Object> toSnapshot() {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("status", status);
        root.put("gold", gold);
        root.put("lives", lives);
        root.put("score", score);
        root.put("wave", wave);
        root.put("maxWaves", MAX_WAVES);
        root.put("paused", paused);
        root.put("speed", speed);
        root.put("simTime", simTime);
        root.put("message", lastMessage);
        root.put("remainingSpawns", spawnQueue.size());

        Map<String, Object> mapObj = new LinkedHashMap<>();
        mapObj.put("id", map.id());
        mapObj.put("name", map.name());
        mapObj.put("subtitle", map.subtitle());
        mapObj.put("width", map.width());
        mapObj.put("height", map.height());
        mapObj.put("rows", map.toRows());
        root.put("map", mapObj);

        List<Map<String, Object>> towerList = new ArrayList<>();
        for (Tower t : towers.values()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.id);
            m.put("type", t.type.name());
            m.put("name", t.type.displayName);
            m.put("x", t.pos.x());
            m.put("y", t.pos.y());
            m.put("level", t.level);
            m.put("range", t.range());
            m.put("damage", t.damage());
            m.put("fireRate", t.fireRate());
            m.put("upgradeCost", t.upgradeCost());
            m.put("sellValue", t.sellValue());
            m.put("angle", t.angle);
            m.put("powered", t.powered);
            m.put("kills", t.kills);
            m.put("color", t.type.color);
            m.put("targeting", t.targeting.name());
            towerList.add(m);
        }
        root.put("towers", towerList);

        List<Map<String, Object>> enemyList = new ArrayList<>();
        for (Enemy e : enemies) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", e.id);
            m.put("type", e.type.name());
            m.put("x", e.x);
            m.put("y", e.y);
            m.put("hp", e.hp);
            m.put("maxHp", e.maxHp);
            m.put("radius", e.type.radius);
            m.put("color", e.type.color);
            m.put("slowed", e.slowTimer > 0);
            enemyList.add(m);
        }
        root.put("enemies", enemyList);

        List<Map<String, Object>> projList = new ArrayList<>();
        for (Projectile p : projectiles) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("x", p.x);
            m.put("y", p.y);
            m.put("color", p.color);
            m.put("type", p.sourceType.name());
            projList.add(m);
        }
        root.put("projectiles", projList);

        List<Map<String, Object>> linkList = new ArrayList<>();
        for (AetherGrid.ConduitLink l : conduitLinks) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("x1", l.x1());
            m.put("y1", l.y1());
            m.put("x2", l.x2());
            m.put("y2", l.y2());
            m.put("active", l.active());
            linkList.add(m);
        }
        root.put("links", linkList);

        List<List<int[]>> paths = new ArrayList<>();
        for (List<GridPos> p : previewPaths) {
            List<int[]> pts = new ArrayList<>(p.size());
            for (GridPos gp : p) pts.add(new int[]{gp.x(), gp.y()});
            paths.add(pts);
        }
        root.put("paths", paths);
        root.put("fx", fx);
        return root;
    }

    public synchronized String toJson() {
        return Json.stringify(toSnapshot());
    }
}

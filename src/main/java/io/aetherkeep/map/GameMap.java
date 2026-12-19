package io.aetherkeep.map;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Grid representation of an AetherKeep tactical arena.
 */
public final class GameMap {
    private final String id;
    private final String name;
    private final String subtitle;
    private final int width;
    private final int height;
    private final TileType[][] tiles;
    private final List<GridPos> spawns = new ArrayList<>();
    private final List<GridPos> crystals = new ArrayList<>();
    private GridPos nexus;

    public GameMap(String id, String name, String subtitle, int width, int height, TileType[][] tiles) {
        this.id = id;
        this.name = name;
        this.subtitle = subtitle;
        this.width = width;
        this.height = height;
        this.tiles = tiles;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                TileType t = tiles[y][x];
                if (t == TileType.SPAWN) spawns.add(new GridPos(x, y));
                else if (t == TileType.NEXUS) nexus = new GridPos(x, y);
                else if (t == TileType.CRYSTAL) crystals.add(new GridPos(x, y));
            }
        }
    }

    public String id() { return id; }
    public String name() { return name; }
    public String subtitle() { return subtitle; }
    public int width() { return width; }
    public int height() { return height; }
    public GridPos nexus() { return nexus; }
    public List<GridPos> spawns() { return Collections.unmodifiableList(spawns); }
    public List<GridPos> crystals() { return Collections.unmodifiableList(crystals); }

    public boolean inBounds(int x, int y) {
        return x >= 0 && y >= 0 && x < width && y < height;
    }

    public TileType tileAt(int x, int y) {
        if (!inBounds(x, y)) return TileType.VOID;
        return tiles[y][x];
    }

    public boolean isWalkableBase(int x, int y) {
        TileType t = tileAt(x, y);
        return t == TileType.BUILD || t == TileType.SPAWN || t == TileType.NEXUS;
    }

    public boolean isBuildableBase(int x, int y) {
        return tileAt(x, y) == TileType.BUILD;
    }

    public List<String> toRows() {
        List<String> rows = new ArrayList<>(height);
        for (int y = 0; y < height; y++) {
            StringBuilder sb = new StringBuilder(width);
            for (int x = 0; x < width; x++) {
                sb.append(switch (tiles[y][x]) {
                    case BUILD -> '.';
                    case WALL -> '#';
                    case SPAWN -> 'S';
                    case NEXUS -> 'N';
                    case CRYSTAL -> 'C';
                    case VOID -> ' ';
                });
            }
            rows.add(sb.toString());
        }
        return rows;
    }
}

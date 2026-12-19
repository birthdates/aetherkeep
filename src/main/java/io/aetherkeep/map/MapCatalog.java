package io.aetherkeep.map;

import java.util.List;
import java.util.Random;

/**
 * Handcrafted arenas and a seeded procedural map generator.
 */
public final class MapCatalog {
    public static final int DEFAULT_WIDTH = 20;
    public static final int DEFAULT_HEIGHT = 12;

    private MapCatalog() {}

    public static List<GameMap> allMaps() {
        return List.of(
                citadelRidge(),
                twinConduits(),
                fracturedSpire()
        );
    }

    public static GameMap byId(String id) {
        if (id == null) return citadelRidge();
        return switch (id) {
            case "twin-conduits" -> twinConduits();
            case "fractured-spire" -> fracturedSpire();
            case "procedural" -> generateProcedural(42L);
            default -> citadelRidge();
        };
    }

    public static GameMap citadelRidge() {
        String[] rows = {
                "####################",
                "#S...#.............#",
                "#....#..C..#####...#",
                "#.##.#.....#...#...#",
                "#.##...###.#.C.#...#",
                "#....#.#.#.#...#..N#",
                "####.#.#.#.###.#...#",
                "#....#...#.....#...#",
                "#.C..#####..##.#...#",
                "#...........##.....#",
                "#S...###....C......#",
                "####################"
        };
        return fromAscii("citadel-ridge", "Citadel Ridge", "Dual-portal canyon with central crystal ridge", rows);
    }

    public static GameMap twinConduits() {
        String[] rows = {
                "####################",
                "#S......C.........N#",
                "#.####..##..####...#",
                "#.#..#..##..#..#...#",
                "#.#C.#......#.C#...#",
                "#.#..###..###..#...#",
                "#......#..#........#",
                "#.###..#..#..###...#",
                "#...#...C....#.....#",
                "#S..#........#.....#",
                "#...#####..###.....#",
                "####################"
        };
        return fromAscii("twin-conduits", "Twin Conduits", "Symmetric kill-boxes rewarding relay chaining", rows);
    }

    public static GameMap fracturedSpire() {
        String[] rows = {
                "####################",
                "#S.................#",
                "#..###...C...###...#",
                "#..#.#.......#.#...#",
                "#..#.#..###..#.#...#",
                "#..#....#C#....#..N#",
                "#..###..###..###...#",
                "#..................#",
                "#...C...###...C....#",
                "#S......#.#........#",
                "#.......#.#........#",
                "####################"
        };
        return fromAscii("fractured-spire", "Fractured Spire", "Open labyrinth ideal for dynamic maze routing", rows);
    }

    public static GameMap generateProcedural(long seed) {
        Random rng = new Random(seed);
        int w = DEFAULT_WIDTH;
        int h = DEFAULT_HEIGHT;
        TileType[][] grid = new TileType[h][w];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                boolean border = x == 0 || y == 0 || x == w - 1 || y == h - 1;
                grid[y][x] = border ? TileType.WALL : TileType.BUILD;
            }
        }
        grid[2][1] = TileType.SPAWN;
        grid[h - 3][1] = TileType.SPAWN;
        grid[h / 2][w - 2] = TileType.NEXUS;

        // Place symmetric pillars with guaranteed horizontal corridors
        for (int x = 4; x < w - 4; x += 3) {
            int gapY = 2 + rng.nextInt(h - 4);
            for (int y = 2; y < h - 2; y++) {
                if (y != gapY && y != gapY + 1 && rng.nextDouble() < 0.45) {
                    grid[y][x] = TileType.WALL;
                }
            }
        }
        // Place Aether crystals
        grid[2][w / 2] = TileType.CRYSTAL;
        grid[h - 3][w / 2] = TileType.CRYSTAL;
        grid[h / 2][w / 3] = TileType.CRYSTAL;

        return new GameMap("procedural", "Procedural Sector #" + Math.abs(seed % 999),
                "Seeded arena with randomized cover", w, h, grid);
    }

    public static GameMap fromAscii(String id, String name, String subtitle, String[] rows) {
        int h = rows.length;
        int w = rows[0].length();
        TileType[][] grid = new TileType[h][w];
        for (int y = 0; y < h; y++) {
            String row = rows[y];
            for (int x = 0; x < w; x++) {
                char c = row.charAt(x);
                grid[y][x] = switch (c) {
                    case '#' -> TileType.WALL;
                    case 'S' -> TileType.SPAWN;
                    case 'N' -> TileType.NEXUS;
                    case 'C' -> TileType.CRYSTAL;
                    case ' ' -> TileType.VOID;
                    default -> TileType.BUILD;
                };
            }
        }
        return new GameMap(id, name, subtitle, w, h, grid);
    }
}

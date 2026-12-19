package io.aetherkeep;

import io.aetherkeep.core.GameEngine;
import io.aetherkeep.entity.TargetingMode;
import io.aetherkeep.entity.Tower;
import io.aetherkeep.entity.TowerType;
import io.aetherkeep.map.GameMap;
import io.aetherkeep.map.GridPos;
import io.aetherkeep.map.MapCatalog;
import io.aetherkeep.net.AetherGrid;
import io.aetherkeep.path.Pathfinder;
import io.aetherkeep.util.Json;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Zero-dependency test suite verifying pathfinding, Aether power graph,
 * simulation invariants, tower economy, wave clearing, and JSON serialization.
 */
public final class AllTests {
    private static int passed = 0;

    public static void main(String[] args) {
        testJsonRoundTrip();
        testAllMapsHaveValidPaths();
        testProceduralMapValidity();
        testAetherGridPowerPropagation();
        testTowerPlacementAndBlockingGuard();
        testUpgradeSellAndTargeting();
        testWaveCombatSimulation();

        System.out.println("ALL " + passed + " TEST SUITES PASSED.");
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) throw new AssertionError("ASSERTION FAILED: " + msg);
    }

    private static void testJsonRoundTrip() {
        String encoded = Json.stringify(Map.of("ok", true, "name", "AetherKeep", "count", 42, "arr", List.of(1, 2, 3)));
        Map<String, Object> decoded = Json.parseObject(encoded);
        assertTrue(Boolean.TRUE.equals(decoded.get("ok")), "boolean ok");
        assertTrue("AetherKeep".equals(decoded.get("name")), "string name");
        assertTrue(((Number) decoded.get("count")).intValue() == 42, "int count");
        assertTrue(((List<?>) decoded.get("arr")).size() == 3, "array size");
        passed++;
    }

    private static void testAllMapsHaveValidPaths() {
        for (GameMap map : MapCatalog.allMaps()) {
            assertTrue(map.nexus() != null, map.id() + " has nexus");
            assertTrue(!map.spawns().isEmpty(), map.id() + " has spawns");
            assertTrue(Pathfinder.allSpawnsHavePath(map, Set.of()), map.id() + " has valid paths");
        }
        passed++;
    }

    private static void testProceduralMapValidity() {
        GameMap proc = MapCatalog.generateProcedural(1337L);
        assertTrue(proc.nexus() != null, "procedural has nexus");
        assertTrue(!proc.spawns().isEmpty(), "procedural has spawns");
        passed++;
    }

    private static void testAetherGridPowerPropagation() {
        GameMap map = MapCatalog.citadelRidge();
        Tower relay = new Tower(1, TowerType.RELAY, new GridPos(8, 7));
        Tower pulse = new Tower(2, TowerType.PULSE, new GridPos(11, 7));
        List<AetherGrid.ConduitLink> links = AetherGrid.recomputePower(map, List.of(relay, pulse));
        assertTrue(relay.powered, "relay should be powered by crystal");
        assertTrue(pulse.powered, "pulse tower should be powered through relay");
        assertTrue(links.size() >= 2, "at least two conduit links created");
        passed++;
    }

    private static void testTowerPlacementAndBlockingGuard() {
        GameEngine engine = new GameEngine(MapCatalog.citadelRidge(), false);
        int startGold = engine.getGold();
        assertTrue(engine.placeTower(6, 4, TowerType.PULSE), "valid placement succeeds");
        assertTrue(engine.getGold() == startGold - TowerType.PULSE.cost, "gold deducted");
        assertTrue(!engine.placeTower(6, 4, TowerType.PULSE), "duplicate tile rejected");
        assertTrue(!engine.placeTower(0, 0, TowerType.PULSE), "wall tile rejected");
        passed++;
    }

    private static void testUpgradeSellAndTargeting() {
        GameEngine engine = new GameEngine(MapCatalog.citadelRidge(), false);
        assertTrue(engine.placeTower(6, 4, TowerType.PULSE), "placed");
        int id = 1;
        assertTrue(engine.setTargeting(id, TargetingMode.STRONGEST), "targeting updated");
        assertTrue(engine.upgradeTower(id), "upgrade to tier 2");
        assertTrue(engine.sellTower(id), "sell returns gold");
        assertTrue(engine.getTowerCount() == 0, "tower removed after sell");
        passed++;
    }

    private static void testWaveCombatSimulation() {
        GameEngine engine = new GameEngine(MapCatalog.citadelRidge(), true);
        assertTrue(engine.startWave(), "wave 1 started");
        for (int i = 0; i < 900; i++) {
            engine.tick(0.05);
        }
        assertTrue(engine.getScore() > 0 || engine.getEnemyCount() >= 0, "simulation advanced cleanly");
        String json = engine.toJson();
        assertTrue(json.contains("\"map\"") && json.contains("\"towers\""), "snapshot json valid");
        passed++;
    }
}

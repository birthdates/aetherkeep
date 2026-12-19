package io.aetherkeep.server;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.aetherkeep.core.GameEngine;
import io.aetherkeep.entity.TargetingMode;
import io.aetherkeep.entity.TowerType;
import io.aetherkeep.map.GameMap;
import io.aetherkeep.map.MapCatalog;
import io.aetherkeep.util.Json;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Embedded HTTP server serving the static Canvas UI and REST simulation API.
 */
public final class AetherServer {
    private final GameEngine engine;
    private final int port;
    private HttpServer server;
    private ScheduledExecutorService ticker;

    public AetherServer(GameEngine engine, int port) {
        this.engine = engine;
        this.port = port;
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/api/health", this::handleHealth);
        server.createContext("/api/maps", this::handleMaps);
        server.createContext("/api/catalog", this::handleCatalog);
        server.createContext("/api/state", this::handleState);
        server.createContext("/api/new", this::handleNew);
        server.createContext("/api/wave/start", this::handleWaveStart);
        server.createContext("/api/tower/place", this::handleTowerPlace);
        server.createContext("/api/tower/upgrade", this::handleTowerUpgrade);
        server.createContext("/api/tower/sell", this::handleTowerSell);
        server.createContext("/api/tower/target", this::handleTowerTarget);
        server.createContext("/api/control", this::handleControl);
        server.createContext("/api/save", this::handleSave);
        server.createContext("/", this::handleStatic);
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();

        ticker = Executors.newSingleThreadScheduledExecutor();
        ticker.scheduleAtFixedRate(() -> {
            try {
                engine.tick(0.05);
            } catch (Throwable ignored) {
            }
        }, 0, 50, TimeUnit.MILLISECONDS);
    }

    public void stop() {
        if (ticker != null) ticker.shutdownNow();
        if (server != null) server.stop(0);
    }

    private void handleHealth(HttpExchange ex) throws IOException {
        sendJson(ex, 200, Json.stringify(Map.of("ok", true, "service", "aetherkeep", "wave", engine.getWave())));
    }

    private void handleMaps(HttpExchange ex) throws IOException {
        List<Map<String, Object>> list = new ArrayList<>();
        for (GameMap m : MapCatalog.allMaps()) {
            list.add(Map.of("id", m.id(), "name", m.name(), "subtitle", m.subtitle()));
        }
        list.add(Map.of("id", "procedural", "name", "Procedural Sector", "subtitle", "Seeded randomized tactical arena"));
        sendJson(ex, 200, Json.stringify(list));
    }

    private void handleCatalog(HttpExchange ex) throws IOException {
        List<Map<String, Object>> towers = new ArrayList<>();
        for (TowerType t : TowerType.values()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", t.name());
            m.put("name", t.displayName);
            m.put("cost", t.cost);
            m.put("damage", t.baseDamage);
            m.put("range", t.baseRange);
            m.put("fireRate", t.baseFireRate);
            m.put("color", t.color);
            m.put("description", t.description);
            towers.add(m);
        }
        sendJson(ex, 200, Json.stringify(towers));
    }

    private void handleState(HttpExchange ex) throws IOException {
        sendJson(ex, 200, engine.toJson());
    }

    private void handleNew(HttpExchange ex) throws IOException {
        Map<String, Object> body = readJson(ex);
        String mapId = String.valueOf(body.getOrDefault("mapId", "citadel-ridge"));
        boolean demo = Boolean.TRUE.equals(body.get("demo"));
        GameMap map = mapId.equals("procedural")
                ? MapCatalog.generateProcedural(System.currentTimeMillis() % 10000)
                : MapCatalog.byId(mapId);
        engine.reset(map, demo);
        sendJson(ex, 200, engine.toJson());
    }

    private void handleWaveStart(HttpExchange ex) throws IOException {
        boolean ok = engine.startWave();
        sendActionResult(ex, ok);
    }

    private void handleTowerPlace(HttpExchange ex) throws IOException {
        Map<String, Object> body = readJson(ex);
        int x = asInt(body.get("x"), -1);
        int y = asInt(body.get("y"), -1);
        TowerType type = TowerType.fromString(String.valueOf(body.getOrDefault("type", "PULSE")));
        boolean ok = engine.placeTower(x, y, type);
        sendActionResult(ex, ok);
    }

    private void handleTowerUpgrade(HttpExchange ex) throws IOException {
        Map<String, Object> body = readJson(ex);
        boolean ok = engine.upgradeTower(asInt(body.get("id"), -1));
        sendActionResult(ex, ok);
    }

    private void handleTowerSell(HttpExchange ex) throws IOException {
        Map<String, Object> body = readJson(ex);
        boolean ok = engine.sellTower(asInt(body.get("id"), -1));
        sendActionResult(ex, ok);
    }

    private void handleTowerTarget(HttpExchange ex) throws IOException {
        Map<String, Object> body = readJson(ex);
        int id = asInt(body.get("id"), -1);
        TargetingMode mode = TargetingMode.fromString(String.valueOf(body.getOrDefault("mode", "FIRST")));
        boolean ok = engine.setTargeting(id, mode);
        sendActionResult(ex, ok);
    }

    private void handleControl(HttpExchange ex) throws IOException {
        Map<String, Object> body = readJson(ex);
        Boolean paused = body.containsKey("paused") ? Boolean.valueOf(String.valueOf(body.get("paused"))) : null;
        Double speed = body.containsKey("speed") ? asDouble(body.get("speed"), 1.0) : null;
        engine.setControl(paused, speed);
        sendJson(ex, 200, engine.toJson());
    }

    private void handleSave(HttpExchange ex) throws IOException {
        byte[] data = engine.toJson().getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.getResponseHeaders().set("Content-Disposition", "attachment; filename=\"aetherkeep-save.json\"");
        ex.sendResponseHeaders(200, data.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(data);
        }
    }

    private void sendActionResult(HttpExchange ex, boolean ok) throws IOException {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("ok", ok);
        payload.put("state", engine.toSnapshot());
        sendJson(ex, ok ? 200 : 400, Json.stringify(payload));
    }

    private void handleStatic(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (path == null || path.equals("/")) path = "/index.html";
        if (path.contains("..")) {
            sendText(ex, 403, "Forbidden", "text/plain");
            return;
        }
        String resource = "/static" + path;
        try (InputStream is = AetherServer.class.getResourceAsStream(resource)) {
            if (is == null) {
                sendText(ex, 404, "Not found: " + path, "text/plain");
                return;
            }
            byte[] bytes = is.readAllBytes();
            ex.getResponseHeaders().set("Content-Type", contentType(path));
            ex.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(bytes);
            }
        }
    }

    private String contentType(String path) {
        if (path.endsWith(".html")) return "text/html; charset=utf-8";
        if (path.endsWith(".css")) return "text/css; charset=utf-8";
        if (path.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (path.endsWith(".svg")) return "image/svg+xml";
        if (path.endsWith(".png")) return "image/png";
        return "application/octet-stream";
    }

    private Map<String, Object> readJson(HttpExchange ex) throws IOException {
        try (InputStream is = ex.getRequestBody()) {
            String raw = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            return Json.parseObject(raw);
        }
    }

    private void sendJson(HttpExchange ex, int status, String json) throws IOException {
        sendText(ex, status, json, "application/json; charset=utf-8");
    }

    private void sendText(HttpExchange ex, int status, String body, String type) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private int asInt(Object o, int fallback) {
        if (o instanceof Number n) return n.intValue();
        try { return Integer.parseInt(String.valueOf(o)); } catch (Exception e) { return fallback; }
    }

    private double asDouble(Object o, double fallback) {
        if (o instanceof Number n) return n.doubleValue();
        try { return Double.parseDouble(String.valueOf(o)); } catch (Exception e) { return fallback; }
    }
}

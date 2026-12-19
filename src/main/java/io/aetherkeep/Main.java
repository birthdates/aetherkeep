package io.aetherkeep;

import io.aetherkeep.core.GameEngine;
import io.aetherkeep.map.GameMap;
import io.aetherkeep.map.MapCatalog;
import io.aetherkeep.server.AetherServer;

/**
 * CLI entrypoint for AetherKeep.
 */
public final class Main {
    public static void main(String[] args) throws Exception {
        int port = 8080;
        String mapId = "citadel-ridge";
        boolean demo = false;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--port" -> { if (i + 1 < args.length) port = Integer.parseInt(args[++i]); }
                case "--map" -> { if (i + 1 < args.length) mapId = args[++i]; }
                case "--demo" -> demo = true;
                case "--help", "-h" -> {
                    System.out.println("Usage: java io.aetherkeep.Main [--port 8080] [--map citadel-ridge] [--demo]");
                    return;
                }
            }
        }

        GameMap map = MapCatalog.byId(mapId);
        GameEngine engine = new GameEngine(map, demo);
        AetherServer server = new AetherServer(engine, port);
        server.start();

        System.out.println("==========================================");
        System.out.println("  AetherKeep Tactical Engine Running");
        System.out.println("  URL  : http://127.0.0.1:" + port);
        System.out.println("  Map  : " + map.name());
        System.out.println("  Demo : " + demo);
        System.out.println("==========================================");

        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        Thread.currentThread().join();
    }
}

# AetherKeep

[![CI](https://github.com/birthdates/aetherkeep/actions/workflows/ci.yml/badge.svg)](https://github.com/birthdates/aetherkeep/actions/workflows/ci.yml)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
![Java 17+](https://img.shields.io/badge/Java-17%2B-orange.svg)

An original **tactical tower defense & Aether-network strategy game** powered by a zero-dependency **Java simulation engine** and an embedded HTTP/JSON server with a polished **HTML5 Canvas + Web Audio** interface.

![AetherKeep Arena Preview](docs/images/preview-arena.svg)

## Features

- **Dynamic A\* Pathfinding**: Placing or salvaging towers immediately recalculates shortest routes from every rift portal to the Nexus. Placement guards prevent completely sealing off enemy lanes.
- **Aether Conduit Power Grid**: BFS graph propagation from the Nexus and Aether Crystals through `Aether Relay` towers. Powered towers fire at **100%** rate; isolated towers drop to **40%** fallback efficiency.
- **5 Distinct Tower Archetypes** (3 upgrade tiers each + targeting modes: `FIRST`, `STRONGEST`, `CLOSEST`, `LOWEST_HP`):
  - **Pulse Turret** — fast kinetic bolts
  - **Cryo Spire** — frost beams that slow advancing enemies
  - **Arc Tesla** — chains lightning across up to 3 nearby targets
  - **Mortar Battery** — long-range splash shells
  - **Aether Relay** — extends the power conduit graph
- **4 Enemy Classes & Escalating Waves**: `Scout`, `Iron Brute` (armored), `Skitter` (swarm), and `Aether Warden` (boss-tier).
- **Multiple Arenas + Procedural Generator**: `Citadel Ridge`, `Twin Conduits`, `Fractured Spire`, and seeded `Procedural Sector` maps.
- **Zero External Dependencies**: Compiles and runs using only the standard JDK (17+) and a custom built-in JSON codec.
- **Interactive Web UI**: Real-time range & placement validation previews, animated conduit links, Web Audio synth SFX, pause/speed controls (`1x` / `2x` / `3x`), and JSON save export.

## Quick Start

Run the game immediately in **demo mode** (with a pre-deployed starter defense formation) with a single command:

```bash
./run.sh
```

Or using `make`:

```bash
make demo
```

Then open **http://localhost:8080** in your browser and press **Start Wave**.

### Useful Commands

| Command | Description |
| :--- | :--- |
| `./run.sh` | Build and launch on port `8080` in demo mode |
| `make build` | Compile Java sources and copy static assets to `out/main` |
| `make test` | Build and run the full Java test suite |
| `make run` | Launch a clean arena on port `8080` |
| `PORT=9090 make demo` | Run demo mode on a custom port |
| `make clean` | Remove compiled artifacts |

## REST API

The embedded Java server exposes a clean JSON API:

- `GET /api/health` — engine liveness & current wave
- `GET /api/maps` — available arenas
- `GET /api/catalog` — tower specs and costs
- `GET /api/state` — full live snapshot (map, towers, enemies, projectiles, conduits, A\* paths, FX)
- `POST /api/new` — `{ "mapId": "citadel-ridge", "demo": true }`
- `POST /api/wave/start` — launch the next wave
- `POST /api/tower/place` — `{ "x": 6, "y": 4, "type": "PULSE" }`
- `POST /api/tower/upgrade` — `{ "id": 1 }`
- `POST /api/tower/sell` — `{ "id": 1 }`
- `POST /api/tower/target` — `{ "id": 1, "mode": "STRONGEST" }`
- `POST /api/control` — `{ "paused": false, "speed": 2 }`
- `GET /api/save` — download current snapshot as JSON

## License

This project is licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see the [LICENSE](LICENSE) file for details.

# Entity Ripper (Minecraft 26.1, Fabric, client-side)

Records structured JSON about every entity the client currently knows about, with an exclude list for entity types.

## Commands
| Command | Description |
|---|---|
| `/entityripper snapshot` | Save one snapshot of all loaded entities (auto-starts a session if needed). |
| `/entityripper start [seconds]` | Start a session; optionally auto-snapshot every N seconds. |
| `/entityripper stop` | End the session and finalize `index.json`. |
| `/entityripper status` | Show state and output folder. |
| `/entityripper exclude add <type>` | Add an entity type (e.g. `minecraft:item`, or just `item`). Tab-completes. |
| `/entityripper exclude remove <type>` | Remove from the list. |
| `/entityripper exclude list` / `clear` | Show / empty the list. |
| `/entityripper nbt <true/false>` | Include full entity SNBT in each record. |

The exclude list is stored in `config/entityripper.json` and can be edited by hand.

## Output
```
.entityripper/session_<timestamp>/
  index.json
  snapshot_001.json   # entities[]: type, uuid, name, position, rotation, velocity, tags,
  snapshot_002.json   # vehicle/passengers, health, held items, item stacks, full SNBT
```

## Limitation
It is client-side, so it only sees entities in your loaded/tracked range (render/simulation distance, and
whatever the server sends). Entities in unloaded chunks cannot be recorded this way.

## Build
Java 25: `./gradlew build` -> `build/libs/`.
Set `fabric_api_version` / `loom_version` in `gradle.properties` from https://fabricmc.net/develop.

## If it doesn't compile on your exact 26.1.x
- `ClientCommandManager` may be named `ClientCommands` in newer Fabric API — change the three imports in `EntityRipperClient`.
- NBT export (`TagValueOutput` / `saveWithoutId` in `Recorder`) is wrapped in try/catch; if names moved, set `/entityripper nbt false` after commenting that block out.

## Project layout
- Java package: `catgirlclaude.entityripper`
- Mod id: `entityripper`
- CI: `.github/workflows/build.yml` builds on every push and uploads the jar as an artifact.

## License
MIT — see [LICENSE](LICENSE).

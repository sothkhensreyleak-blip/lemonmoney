# MobMoneyPlugin

Minecraft Paper/Spigot plugin for earning random money from killing **CHICKEN**, **COW**, and **SHEEP** with colored Small Caps holograms above spawned mobs and multi-zone spawn commands.

## GitHub Actions Auto-Build
Every push or pull request to `main` (or manual run via **Actions -> Build MobMoneyPlugin JAR -> Run workflow**) automatically compiles `target/MobMoneyPlugin.jar` and uploads it under **Artifacts -> MobMoneyPlugin-JAR**.

## Commands
- `/mobmoney create <zone>` — Create a spawn zone at your current location
- `/mobmoney delete <zone>` — Delete an existing spawn zone
- `/mobmoney spawn <zone> [amount]` — Spawn mobs with colored small-caps holograms
- `/mobmoney setmoney <CHICKEN|COW|SHEEP> <min> <max>` — Set random reward range and save to `config.yml`
- `/mobmoney reload` — Reload `config.yml`

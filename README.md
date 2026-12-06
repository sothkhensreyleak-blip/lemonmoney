# LemonMoney (v1.1.0)

Minecraft Paper/Spigot plugin for earning random money from killing **CHICKEN**, **COW**, and **SHEEP** with colored Small Caps holograms, automatic timed zone respawning, tab completion, and English chat messages.

## GitHub Actions Auto-Build
Every push or pull request to `main` (or manual run via **Actions -> Build LemonMoney JAR -> Run workflow**) automatically compiles `target/LemonMoney.jar` and uploads it under **Artifacts -> LemonMoney-1.1.0-JAR**.

## Commands
- `/lemonmoney` — Show all available commands and version
- `/lemonmoney create <zone> [minutes] [amount]` — Create a spawn zone (and optionally set auto-spawn minutes & mob amount)
- `/lemonmoney delete <zone>` — Delete a spawn zone
- `/lemonmoney spawn <zone> [amount]` — Spawn mobs immediately with small-caps holograms
- `/lemonmoney setmoney <CHICKEN|COW|SHEEP> <min> <max>` — Set random reward range and save to `config.yml`
- `/lemonmoney setinterval <minutes>` — Set auto-spawn interval in minutes for all zones
- `/lemonmoney list` — List created zones and current auto-spawn interval
- `/lemonmoney reload` — Reload `config.yml` and restart the auto-spawn timer

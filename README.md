# Last Rite SMP

Fabric mod for Minecraft 1.21.11. Six one-of-a-kind mythic weapons, forged in rituals everyone can raid.
The older Paper plugin version is on the `paper-plugin` branch.

## Install
Every player **and** the server need:
1. Fabric Loader for Minecraft 1.21.11
2. Fabric API for 1.21.11
3. `last-rite-smp-x.y.z.jar` in the `mods` folder

Settings are in `config/lastrite.json5` on the server. Run `/lastrite reload` after editing.
Ownership, kills, cooldowns and the running ritual are saved in `lastrite.dat` inside the world folder.

## Players
- Right-click a crafting table for the mythic page.
- `/mythics` shows weapons, recipes, kills and owners.
- `/keybinds` chooses the key for each ability, weapon and hand.
- Default keys: R, V, G, B for the main hand and Z, H, J, K for the offhand. Change them in Options > Controls.

## Admins (operators)
| Command | What it does |
|---|---|
| `/lastrite give <weapon> [player]` | Creates the weapon, if it does not exist |
| `/lastrite reset <weapon>` | Cancels any copy and lets it be forged again, even if destroyed |
| `/lastrite lock` / `release <weapon>` | Blocks or allows forging and abilities |
| `/lastrite ritual start <weapon> [x y z]` | Free ritual at a crafting table |
| `/lastrite ritual stop` | Stops it and drops the ingredients |
| `/lastrite ritual skip [seconds left]` | Jumps ahead |
| `/lastrite doomsday skip <seconds after start>` | Jumps ahead in a running Doomsday |
| `/lastrite testmode [true/false]` | No cooldowns, all abilities unlocked |
| `/lastrite setkills <weapon> <number>` | Sets the kill count |
| `/lastrite info` | Status and last known place of every weapon |

## Build
`./gradlew build` with Java 25 running Gradle. GitHub Actions builds every push and plays the finished jar in a real game window.

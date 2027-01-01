# Last Rite SMP

Paper 1.21.11 plugin. Six one-of-a-kind mythic weapons, forged in rituals everyone can raid.

## Install
1. Use a Paper 1.21.11 server with Java 21.
2. Put `LastRiteSMP-x.y.z.jar` in `plugins/` and start the server.
3. Edit `plugins/LastRiteSMP/config.yml`, then run `/lastrite reload`.

## Players
- Right-click a crafting table to open the mythic page.
- `/mythics` shows weapons, recipes, kills and owners.
- `/keybinds` sets the keys for each weapon and hand.

## Admins (`lastrite.admin`, ops by default)
| Command | What it does |
|---|---|
| `/lastrite give <weapon> <player>` | Creates the weapon, if it does not exist |
| `/lastrite reset <weapon>` | Cancels any copy and lets it be forged again, even if destroyed |
| `/lastrite lock <weapon>` / `release <weapon>` | Blocks or allows forging and abilities |
| `/lastrite ritual start <weapon>` | Free ritual at the crafting table you look at |
| `/lastrite ritual stop` | Stops it and drops the ingredients |
| `/lastrite ritual skip [seconds]` | Jumps ahead, leaving this many seconds |
| `/lastrite testmode [on/off]` | No cooldowns, all abilities unlocked |
| `/lastrite setkills <weapon> <number>` | Sets the kill count |
| `/lastrite info` | Status and last known place of every weapon |
| `/lastrite reload` | Reloads config.yml |

Saved data is in `plugins/LastRiteSMP/data.yml`. Do not edit it while the server runs.

## Build
`./gradlew build`. The jar is in `build/libs/`. GitHub Actions builds every push.

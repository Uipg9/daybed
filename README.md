<p align="center"><img src="src/main/resources/assets/daybed/icon.png" width="128" alt="Daybed icon"></p>

# Daybed

Sleep in a bed at any time of day. Fabric mod for Minecraft 26.3 (Java 25, Mojang names). Requires Fabric API only. Singleplayer and server.

- **During the day:** you sleep until dusk (time 12542, when monsters start to spawn), then wake up.
- **At night:** you sleep until morning, like vanilla.
- Waking up is vanilla's own wake-up: same fade, weather clears, the phantom timer resets, and the bed
  sets your spawn point.
- Vanilla checks still apply: monsters nearby, bed too far away or blocked.
- `players_sleeping_percentage` is respected in multiplayer.
- Nether and End beds still explode. Straw beds keep their vanilla rule.
- No new items, blocks or screens.

## Coming from "Sleep Anytime You Want" + the "sleep" library
That library sets `players_sleeping_percentage` to 101, which turns night skips off. Daybed puts exactly
101 back to 100 when the world loads (one line in the log). Remove both old jars before adding Daybed.

## How it works
Two small mixins, no copied code:
- `AbstractBedBlock.getBedRule`: a regular bed's "only when dark" rule becomes "always". The same rule
  decides whether a sleeper is woken because it's bright, so daytime sleepers aren't kicked out.
- `ServerLevel.tick`: vanilla's sleep skip goes to dusk instead of morning when it's daytime.

## Build
`.\scripts\verify.ps1` (build, JUnit, server gametests, client gametest). Jar: `build\libs\daybed-<version>.jar`.

| | Version |
|---|---|
| Minecraft | 26.3 |
| Fabric Loader | 0.20.1+ |
| Fabric API | 0.166.2+26.3 |
| Java | 25 |

License: CC0-1.0.

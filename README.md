<p align="center"><img src="src/main/resources/assets/daybed/icon.png" width="128" alt="Daybed icon"></p>

# Daybed

Sleep in a bed at any time of day. Fabric mod for Minecraft 26.3 (Java 25, Mojang names). Requires Fabric API only. Singleplayer and server.

- **During the day:** you sleep until dusk (time 12542, when monsters start to spawn), then wake up.
- **At night:** you sleep until morning, like vanilla.
- Lying down is vanilla's: the bed sets your spawn point and the phantom timer resets (both happen when
  you get into bed, day or night).
- Waking up is vanilla's own wake-up: same fade, and rain or a thunderstorm clears.
- Daytime thunderstorm: Daybed still skips to dusk (12542) and clears the storm. Vanilla would skip a
  thunderstorm to the next morning instead.
- Vanilla checks still apply: monsters nearby, bed too far away or blocked.
- `players_sleeping_percentage` is respected in multiplayer. If not enough players are asleep, a daytime
  sleeper stays in bed (it doesn't get woken because it's bright) until they click "Leave Bed".
- Nether and End beds still explode. Straw beds keep their vanilla rule.
- No new items, blocks or screens.

## Coming from "Sleep Anytime You Want" + the "sleep" library
That library sets `players_sleeping_percentage` to 101, which turns night skips off. Daybed puts exactly
101 back to 100 when the world loads (one line in the log). Remove both old jars before adding Daybed.

## How it works
Two small mixins, no copied code:
- `AbstractBedBlock.getBedRule`: a regular bed's "only when dark" rule becomes "always". The same rule
  decides whether a sleeper is woken because it's bright, so daytime sleepers aren't kicked out.
- `ServerLevel.tick`: vanilla's sleep skip runs as normal, then goes to dusk instead of morning when it
  started in the daytime. A clock without vanilla's wake-up marker is left alone.

## Build
`.\scripts\verify.ps1` (build, JUnit, server gametests, client gametest). Jar: `build\libs\daybed-<version>.jar`.

| | Version |
|---|---|
| Minecraft | 26.3 |
| Fabric Loader | 0.20.1+ |
| Fabric API | 0.167.0+26.3 |
| Java | 25 |

License: CC0-1.0.

# Daybed: working notes for Claude

- Minecraft 26.3 Fabric mod. Java 25. Unobfuscated: use Mojang names, never add mappings/yarn.
- TDD: pure logic gets a failing JUnit test in `src/test` first. In-game behaviour is covered by the
  server gametests in `src/main/java/dev/brian/daybed/gametest/DaybedGameTests.java` (run by `build`
  via `runGameTest`). The client gametest only checks the game boots with the mixins applied.
- Shell is Windows PowerShell: use `.\gradlew.bat`. Filter Gradle output to errors only.
- Verify with `.\scripts\verify.ps1` (build + unit tests + server gametests + client gametest).
- Never kill processes to stop the client: `runClientGameTest` exits by itself.
- Gametests share one level clock and one sleep status, so all time/sleep checks stay in ONE sequential
  test. Mock players are not ticked by the server: call `doTick()` on them.
- Mod Menu is dev-only (`localRuntime`); do not make it a hard dependency.

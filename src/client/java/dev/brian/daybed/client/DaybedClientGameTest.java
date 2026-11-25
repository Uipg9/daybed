package dev.brian.daybed.client;

import dev.brian.daybed.Daybed;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.TitleScreen;

/**
 * Boot smoke test: the client starts with Daybed's mixins applied ({@code defaultRequire: 1} makes a
 * broken mixin crash the boot) and a world loads. Sleep behaviour itself is covered by the server
 * gametests in {@code DaybedGameTests}.
 */
public class DaybedClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (!FabricLoader.getInstance().isModLoaded(Daybed.MOD_ID)) {
			throw new AssertionError(Daybed.MOD_ID + " is not loaded");
		}
		context.waitForScreen(TitleScreen.class);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			context.waitTicks(60);
			boolean inWorld = context.computeOnClient(mc -> mc.player != null && mc.level != null);
			if (!inWorld) {
				throw new AssertionError("player/level missing after world creation");
			}
			context.takeScreenshot("in_world");
		}
	}
}

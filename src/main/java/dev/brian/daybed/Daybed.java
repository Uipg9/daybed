package dev.brian.daybed;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.gamerules.GameRules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Daybed implements ModInitializer {
	public static final String MOD_ID = "daybed";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ServerLifecycleEvents.SERVER_STARTED.register(Daybed::migrateLegacyGamerule);
	}

	/** Undo the old "sleep" library's {@code players_sleeping_percentage 101}, which turns off night skips. */
	public static void migrateLegacyGamerule(MinecraftServer server) {
		var rules = server.getGameRules();
		if (LegacyGamerule.shouldReset(rules.get(GameRules.PLAYERS_SLEEPING_PERCENTAGE))) {
			rules.set(GameRules.PLAYERS_SLEEPING_PERCENTAGE, LegacyGamerule.VANILLA_DEFAULT, server);
			LOGGER.info("Daybed: players_sleeping_percentage was 101 (left by the old sleep library); set it back to 100");
		}
	}
}

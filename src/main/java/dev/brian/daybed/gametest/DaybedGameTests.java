package dev.brian.daybed.gametest;

import com.mojang.authlib.GameProfile;
import dev.brian.daybed.AnytimeBeds;
import dev.brian.daybed.Daybed;
import dev.brian.daybed.SkipTarget;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Server gametests (run by {@code .\gradlew.bat build} via runGameTest).
 *
 * <p>All clock and sleeping checks live in ONE sequential test: gametests in a batch run at the same
 * time, and the clock, the gamerule and "enough players sleeping" are shared by the whole level.
 */
public class DaybedGameTests {
	private static final BlockPos BED = new BlockPos(2, 1, 2);
	private static final Block RED_BED = Blocks.BED.pick(DyeColor.RED);

	@GameTest(maxTicks = 1200)
	public void sleepAnyTime(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		Holder<WorldClock> clock = level.dimensionType().defaultClock().orElseThrow();
		var rules = level.getGameRules();
		rules.set(GameRules.ADVANCE_TIME, true, level.getServer());

		floor(helper);
		helper.placeBlock(BED, RED_BED, Direction.NORTH);
		BlockPos bedAbs = helper.absolutePos(BED);
		ServerPlayer[] survivor = new ServerPlayer[1];
		ServerPlayer[] sleeper = new ServerPlayer[1];

		helper.startSequence()
			// 1. Migration: the old library's 101 goes back to 100; other values are left alone.
			.thenExecute(() -> {
				rules.set(GameRules.PLAYERS_SLEEPING_PERCENTAGE, 101, level.getServer());
				Daybed.migrateLegacyGamerule(level.getServer());
				helper.assertValueEqual(rules.get(GameRules.PLAYERS_SLEEPING_PERCENTAGE), 100, "migrated 101");
				rules.set(GameRules.PLAYERS_SLEEPING_PERCENTAGE, 50, level.getServer());
				Daybed.migrateLegacyGamerule(level.getServer());
				helper.assertValueEqual(rules.get(GameRules.PLAYERS_SLEEPING_PERCENTAGE), 50, "left 50 alone");
				rules.set(GameRules.PLAYERS_SLEEPING_PERCENTAGE, 100, level.getServer());
			})
			// 2. A survival player can't sleep at noon with a monster next to the bed (vanilla check kept).
			.thenExecute(() -> {
				setTime(level, clock, 6000);
				helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(4, 1, 4));
				survivor[0] = survivalPlayer(helper);
				survivor[0].snapTo(bedAbs.getX() + 0.5, bedAbs.getY(), bedAbs.getZ() + 1.5);
				helper.useBlock(BED, survivor[0]);
				helper.assertFalse(survivor[0].isSleeping(), "slept with a zombie next to the bed");
				helper.killAllEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class);
				level.getServer().getPlayerList().remove(survivor[0]);
			})
			// 3. Noon: the player can lie down and is NOT kicked out because it's bright.
			.thenExecuteAfter(2, () -> {
				setTime(level, clock, 6000);
				sleeper[0] = helper.makeMockServerPlayerInLevel();
				sleeper[0].snapTo(bedAbs.getX() + 0.5, bedAbs.getY(), bedAbs.getZ() + 1.5);
				helper.useBlock(BED, sleeper[0]);
				helper.assertTrue(sleeper[0].isSleeping(), "could not sleep at noon");
			})
			// The mock player's connection is never ticked, so tick the player here (this runs Player.tick's
			// "it's bright, wake up" check). It must stay asleep until the skip.
			.thenExecuteFor(110, () -> {
				sleeper[0].doTick();
				helper.assertTrue(sleeper[0].isSleeping() || timeOf(level, clock) >= SkipTarget.DUSK, "woken up at noon before the skip");
			})
			// ...then the skip lands on dusk the same day and wakes the player.
			.thenWaitUntil(() -> {
				helper.assertFalse(sleeper[0].isSleeping(), "still sleeping");
				long t = timeOf(level, clock);
				helper.assertTrue(t >= SkipTarget.DUSK && t < SkipTarget.DUSK + 50, "day skip landed at " + t);
			})
			// 4. Night: sleep again, wake at the next morning.
			.thenExecuteAfter(5, () -> {
				setTime(level, clock, 18000);
				helper.useBlock(BED, sleeper[0]);
				helper.assertTrue(sleeper[0].isSleeping(), "could not sleep at night");
			})
			.thenExecuteFor(110, () -> sleeper[0].doTick())
			.thenWaitUntil(() -> {
				helper.assertFalse(sleeper[0].isSleeping(), "still sleeping at night");
				long t = timeOf(level, clock);
				helper.assertTrue(t >= SkipTarget.DAY_LENGTH && t < SkipTarget.DAY_LENGTH + 50, "night skip landed at " + t);
			})
			.thenExecute(() -> level.getServer().getPlayerList().remove(sleeper[0]))
			.thenSucceed();
	}

	/** Only regular beds' WHEN_DARK rule is relaxed: Nether/End beds still explode, straw beds stay vanilla. */
	@GameTest
	public void onlyRegularOverworldBedsChange(GameTestHelper helper) {
		helper.assertValueEqual(AnytimeBeds.relax(BedRule.DESTROY_ON_USE), BedRule.DESTROY_ON_USE, "nether/end rule");
		helper.assertValueEqual(AnytimeBeds.relax(BedRule.CAN_SLEEP_WHEN_DARK).canSleep(), BedRule.Rule.ALWAYS, "overworld rule");

		floor(helper);
		helper.placeBlock(BED, RED_BED, Direction.NORTH);
		helper.placeBlock(new BlockPos(5, 1, 2), Blocks.STRAW_BED, Direction.NORTH);
		ServerLevel level = helper.getLevel();
		BedRule bed = ((AbstractBedBlock) RED_BED).getBedRule(level, helper.absolutePos(BED));
		BedRule straw = ((AbstractBedBlock) Blocks.STRAW_BED).getBedRule(level, helper.absolutePos(new BlockPos(5, 1, 2)));
		helper.assertValueEqual(bed.canSleep(), BedRule.Rule.ALWAYS, "red bed rule");
		helper.assertValueEqual(straw.canSleep(), BedRule.Rule.WHEN_DARK, "straw bed rule");
		helper.succeed();
	}

	private static void floor(GameTestHelper helper) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(x, 0, z, Blocks.STONE);
			}
		}
	}

	private static void setTime(ServerLevel level, Holder<WorldClock> clock, long ticks) {
		level.getServer().clockManager().setTotalTicks(clock, ticks);
	}

	private static long timeOf(ServerLevel level, Holder<WorldClock> clock) {
		return level.getServer().clockManager().getInstance(clock).totalTicks();
	}

	/** Like {@link GameTestHelper#makeMockServerPlayerInLevel()} but survival, so the monster check runs. */
	private static ServerPlayer survivalPlayer(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "survivor"), false);
		ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation()) {
			@Override
			public GameType gameMode() {
				return GameType.SURVIVAL;
			}
		};
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		return player;
	}
}

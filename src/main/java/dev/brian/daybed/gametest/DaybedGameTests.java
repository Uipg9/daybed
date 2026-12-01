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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Server gametests (run by {@code .\gradlew.bat build} via runGameTest).
 *
 * <p>All clock and sleeping checks live in ONE sequential test: gametests in a batch run at the same
 * time, and the clock, the gamerule and "enough players sleeping" are shared by the whole level.
 */
public class DaybedGameTests {
	private static final BlockPos BED = new BlockPos(2, 1, 2);
	private static final Block RED_BED = Blocks.BED.pick(DyeColor.RED);

	@GameTest(maxTicks = 3000)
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
		ServerPlayer[] awake = new ServerPlayer[1];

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
				// Lying down at noon still sets the spawn point to the bed (foot or head half).
				ServerPlayer.RespawnConfig respawn = sleeper[0].getRespawnConfig();
				helper.assertTrue(respawn != null, "no spawn point after sleeping at noon");
				helper.assertValueEqual(respawn.respawnData().dimension(), level.dimension(), "spawn dimension");
				helper.assertTrue(respawn.respawnData().pos().distManhattan(bedAbs) <= 1, "spawn not at the bed: " + respawn.respawnData().pos());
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
			// 5. Rain at noon: the dusk skip still clears the weather (vanilla's wake-up path).
			.thenExecuteAfter(5, () -> {
				rules.set(GameRules.ADVANCE_WEATHER, true, level.getServer());
				level.getWeatherData().setClearWeatherTime(0);
				level.getWeatherData().setRaining(true);
				level.getWeatherData().setRainTime(100000);
				level.setRainLevel(1.0F);
				setTime(level, clock, 6000);
				helper.useBlock(BED, sleeper[0]);
				helper.assertTrue(sleeper[0].isSleeping(), "could not sleep at noon in the rain");
			})
			.thenExecuteFor(110, () -> sleeper[0].doTick())
			.thenWaitUntil(() -> {
				helper.assertFalse(sleeper[0].isSleeping(), "still sleeping in the rain");
				long t = timeOf(level, clock);
				helper.assertTrue(t >= SkipTarget.DUSK && t < SkipTarget.DUSK + 50, "rainy day skip landed at " + t);
				helper.assertFalse(level.getWeatherData().isRaining(), "weather not cleared by the skip");
			})
			// rainLevel fades out over a few seconds after the weather is cleared.
			.thenWaitUntil(() -> helper.assertFalse(level.isRaining(), "still raining after the skip"))
			// 6. advance_time off: the sleeper is woken but the clock does not move.
			.thenExecuteAfter(5, () -> {
				rules.set(GameRules.ADVANCE_TIME, false, level.getServer());
				setTime(level, clock, 6000);
				helper.useBlock(BED, sleeper[0]);
				helper.assertTrue(sleeper[0].isSleeping(), "could not sleep at noon with advance_time off");
			})
			.thenExecuteFor(110, () -> sleeper[0].doTick())
			.thenWaitUntil(() -> helper.assertFalse(sleeper[0].isSleeping(), "still sleeping with advance_time off"))
			.thenExecute(() -> {
				long t = timeOf(level, clock);
				helper.assertTrue(t < 6200, "skipped with advance_time off, time " + t);
				rules.set(GameRules.ADVANCE_TIME, true, level.getServer());
			})
			// 7. Two players, 100% needed: one sleeping at noon does not skip; the sleeper stays in bed.
			.thenExecuteAfter(5, () -> {
				rules.set(GameRules.PLAYERS_SLEEPING_PERCENTAGE, 100, level.getServer());
				awake[0] = helper.makeMockServerPlayerInLevel();
				setTime(level, clock, 6000);
				helper.useBlock(BED, sleeper[0]);
				helper.assertTrue(sleeper[0].isSleeping(), "could not sleep at noon with two players");
			})
			.thenExecuteFor(200, () -> {
				sleeper[0].doTick();
				helper.assertTrue(sleeper[0].isSleeping(), "sleeper woken with only half the players asleep");
				long t = timeOf(level, clock);
				helper.assertTrue(t < SkipTarget.DUSK, "skipped with only half the players asleep, time " + t);
			})
			.thenExecute(() -> {
				level.getServer().getPlayerList().remove(awake[0]);
				level.getServer().getPlayerList().remove(sleeper[0]);
			})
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

	/** A regular bed in the Nether still explodes when used (the relaxed rule never touches DESTROY_ON_USE). */
	@GameTest
	public void netherBedExplodes(GameTestHelper helper) {
		ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
		helper.assertTrue(nether != null, "no Nether level");
		// Above the bedrock roof: nothing but air around, so the explosion and its fire harm nothing.
		BlockPos bedAbs = helper.absolutePos(BED);
		BlockPos foot = new BlockPos(bedAbs.getX(), 200, bedAbs.getZ());
		BlockPos head = foot.relative(Direction.NORTH);
		BlockState footState = RED_BED.defaultBlockState().setValue(AbstractBedBlock.FACING, Direction.NORTH);
		nether.setBlock(foot, footState, Block.UPDATE_ALL);
		nether.setBlock(head, footState.setValue(AbstractBedBlock.PART, BedPart.HEAD), Block.UPDATE_ALL);
		helper.assertTrue(nether.getBlockState(head).getBlock() == RED_BED, "bed not placed in the Nether");

		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		nether.getBlockState(foot).useWithoutItem(nether, player, new BlockHitResult(Vec3.atCenterOf(foot), Direction.UP, foot, false));
		helper.assertFalse(player.isSleeping(), "slept in a Nether bed");
		helper.assertFalse(nether.getBlockState(foot).getBlock() == RED_BED, "Nether bed foot still there");
		helper.assertFalse(nether.getBlockState(head).getBlock() == RED_BED, "Nether bed head still there");
		nether.getServer().getPlayerList().remove(player);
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

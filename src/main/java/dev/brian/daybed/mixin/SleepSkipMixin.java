package dev.brian.daybed.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.brian.daybed.SkipTarget;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.ClockTimeMarker;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla's sleep skip always jumps to the next morning. Daybed sends a daytime skip to dusk instead.
 * Only the target time changes: vanilla still wakes everyone and clears the weather right after.
 * Vanilla's move always runs first, so a clock without the wake-up marker is left alone, and the
 * night skip is vanilla's own.
 */
@Mixin(ServerLevel.class)
abstract class SleepSkipMixin {
	@WrapOperation(
		method = "tick",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/clock/ServerClockManager;moveToTimeMarker(Lnet/minecraft/core/Holder;Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/world/clock/ServerClockManager$MoveResult;")
	)
	private ServerClockManager.MoveResult daybed$skipToDuskOrMorning(
		ServerClockManager clocks, Holder<WorldClock> clock, ResourceKey<ClockTimeMarker> marker, Operation<ServerClockManager.MoveResult> original
	) {
		long start = clocks.getInstance(clock).totalTicks();
		ServerClockManager.MoveResult result = original.call(clocks, clock, marker);
		if (result == ServerClockManager.MoveResult.NO_TIME_MARKER_FOUND || !SkipTarget.isDaytime(start)) {
			return result;
		}
		clocks.setTotalTicks(clock, SkipTarget.of(start));
		return ServerClockManager.MoveResult.MOVED;
	}
}

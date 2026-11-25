package dev.brian.daybed.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.brian.daybed.AnytimeBeds;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.BedBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Regular beds may be slept in any time. The same rule decides whether a sleeper is woken because
 * it's bright ({@code Player.tick}), so this also stops daytime sleepers being kicked out instantly.
 * Straw beds keep their vanilla rule.
 */
@Mixin(AbstractBedBlock.class)
abstract class BedRuleMixin {
	@ModifyReturnValue(method = "getBedRule", at = @At("RETURN"))
	private BedRule daybed$sleepAnyTime(BedRule rule) {
		return (Object) this instanceof BedBlock ? AnytimeBeds.relax(rule) : rule;
	}
}

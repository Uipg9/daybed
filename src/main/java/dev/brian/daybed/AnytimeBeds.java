package dev.brian.daybed;

import net.minecraft.world.attribute.BedRule;

/** Turns "sleep only when dark" into "sleep any time". Every other rule (Nether/End explode) is untouched. */
public final class AnytimeBeds {
	private AnytimeBeds() {
	}

	public static BedRule relax(BedRule rule) {
		if (rule.canSleep() != BedRule.Rule.WHEN_DARK) {
			return rule;
		}
		return new BedRule(BedRule.Rule.ALWAYS, rule.canSetSpawn(), rule.destroyOnUse(), rule.destroyOnLeave(), rule.errorMessage());
	}
}

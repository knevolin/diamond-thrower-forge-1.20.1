package com.diamondthrower.entity.ai;

import com.diamondthrower.entity.DiamondThrowerEntity;
import com.diamondthrower.entity.PandaEscort;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;

/** Подходит к обидчику и бьёт мечом раз в секунду. Кого бить, решает DefendTargetGoal. */
public class SwordDefenseGoal extends MeleeAttackGoal {
	private static final double SPEED = 1.0;

	private final DiamondThrowerEntity thrower;

	public SwordDefenseGoal(DiamondThrowerEntity mob) {
		super(mob, SPEED, true);
		this.thrower = mob;
	}

	@Override
	public boolean canUse() {
		return !this.mustFetchPanda() && super.canUse();
	}

	@Override
	public boolean canContinueToUse() {
		return !this.mustFetchPanda() && super.canContinueToUse();
	}

	/** Начав возвращаться к панде, моб доходит до неё, иначе он метался бы на пределе длины поводка. */
	private boolean isFetchingPanda() {
		return this.thrower.goalSelector.getRunningGoals().anyMatch(running -> running.getGoal() instanceof FetchPandaGoal);
	}

	/** Погоня не должна рвать поводки: сначала моб возвращается к отставшей панде. Того, кто рядом, бьёт в любом случае. */
	private boolean mustFetchPanda() {
		LivingEntity target = this.thrower.getTarget();
		return target != null && this.thrower.distanceToSqr(target) > this.getAttackReachSqr(target)
				&& (this.isFetchingPanda() || PandaEscort.findStraggler(this.thrower) != null);
	}
}

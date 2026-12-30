package com.diamondthrower.entity.ai;

import com.diamondthrower.ModConstants;
import com.diamondthrower.entity.DiamondThrowerEntity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;

/**
 * Выбирает, от кого защищаться: того, кто ударил или попал стрелой. Сам моб первым не нападает.
 * Отличия от ванильной цели: переключается на более близкого обидчика и со временем успокаивается.
 */
public class DefendTargetGoal extends HurtByTargetGoal {
	public DefendTargetGoal(DiamondThrowerEntity mob) {
		super(mob);
	}

	/** Если вернуть false, цель закончится, а в следующий раз canUse выберет последнего обидчика. */
	@Override
	public boolean canContinueToUse() {
		return !this.hasCalmedDown() && !this.isNewAttackerCloser() && super.canContinueToUse();
	}

	private boolean hasCalmedDown() {
		int lastBlow = Math.max(this.mob.getLastHurtByMobTimestamp(), this.mob.getLastHurtMobTimestamp());
		return this.mob.tickCount - lastBlow > ModConstants.DEFENSE_MEMORY_TICKS;
	}

	private boolean isNewAttackerCloser() {
		LivingEntity current = this.mob.getTarget();
		LivingEntity attacker = this.mob.getLastHurtByMob();
		return current != null && attacker != null && attacker != current && this.mob.canAttack(attacker)
				&& this.mob.distanceToSqr(attacker) < this.mob.distanceToSqr(current);
	}
}

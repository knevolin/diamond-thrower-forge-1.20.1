package com.diamondthrower.entity.ai;

import java.util.EnumSet;

import com.diamondthrower.ModConstants;
import com.diamondthrower.entity.DiamondThrowerEntity;
import com.diamondthrower.entity.PandaEscort;

import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Panda;

import javax.annotation.Nullable;

/** Панда медленнее моба и застревает у деревьев. Моб возвращается к отставшей, пока поводок не порвался. */
public class FetchPandaGoal extends Goal {
	private static final double SPEED = 0.8;
	private static final int REPATH_INTERVAL_TICKS = 10;

	private final DiamondThrowerEntity mob;
	private @Nullable Panda panda;
	private int repathCooldown;

	public FetchPandaGoal(DiamondThrowerEntity mob) {
		this.mob = mob;
		this.setFlags(EnumSet.of(Goal.Flag.MOVE));
	}

	@Override
	public boolean canUse() {
		this.panda = PandaEscort.findStraggler(this.mob);
		return this.panda != null;
	}

	@Override
	public boolean canContinueToUse() {
		return this.panda != null && PandaEscort.isLedBy(this.panda, this.mob)
				&& this.mob.distanceTo(this.panda) > ModConstants.PANDA_CLOSE_DISTANCE;
	}

	@Override
	public void start() {
		this.repathCooldown = 0;
	}

	@Override
	public void tick() {
		if (this.panda != null && --this.repathCooldown <= 0) {
			this.repathCooldown = this.adjustedTickDelay(REPATH_INTERVAL_TICKS);
			this.mob.getNavigation().moveTo(this.panda, SPEED);
		}
	}

	@Override
	public void stop() {
		this.panda = null;
		this.mob.getNavigation().stop();
	}
}

package com.diamondthrower.entity.ai;

import java.util.EnumSet;
import java.util.List;

import com.diamondthrower.ModConstants;
import com.diamondthrower.entity.DiamondThrowerEntity;
import com.diamondthrower.entity.PandaEscort;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.decoration.ArmorStand;

import javax.annotation.Nullable;

/**
 * Находит цель, смотрит на неё и бросает алмазы. Цели ИИ (Goal) выполняются только на сервере.
 * Флаг LOOK без MOVE: моб может смотреть на цель и одновременно идти.
 */
public class ThrowDiamondsGoal extends Goal {
	private static final int SEARCH_INTERVAL_TICKS = 10;
	/** За сколько тиков до броска притормозить, если цель сбоку или сзади: столько нужно на разворот туловища. */
	private static final int TURN_TICKS = 20;
	private static final float MAX_BODY_ANGLE = 45.0F;
	private static final float MAX_HEAD_ANGLE = 15.0F;

	// forNonCombat: подходят и игроки в креативе, и мирная сложность. Наблюдатели не подходят.
	// Стойка для брони в коде игры – LivingEntity, но живым существом не является.
	// Свои панды тоже не цель: они всегда ближе всех, и игроку алмазы бы не доставались.
	private final TargetingConditions targeting = TargetingConditions.forNonCombat()
			.range(ModConstants.TARGET_RADIUS)
			.selector(target -> !(target instanceof DiamondThrowerEntity) && !(target instanceof ArmorStand)
					&& !this.isLedByMob(target));

	private final DiamondThrowerEntity mob;
	private @Nullable LivingEntity target;
	private int searchCooldown;
	private int throwCooldown;
	private int throwsLeft;

	public ThrowDiamondsGoal(DiamondThrowerEntity mob) {
		this.mob = mob;
		this.setFlags(EnumSet.of(Goal.Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		// Пока моб защищается, алмазы он не бросает.
		if (this.mob.getTarget() != null || --this.searchCooldown > 0) {
			return false;
		}

		this.searchCooldown = reducedTickDelay(SEARCH_INTERVAL_TICKS);
		this.target = this.findNearestTarget();
		return this.target != null;
	}

	@Override
	public boolean canContinueToUse() {
		return this.mob.getTarget() == null && this.target != null && this.targeting.test(this.mob, this.target);
	}

	/** По умолчанию цели ИИ обновляются через тик, а таймеру нужен каждый. */
	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void start() {
		this.throwsLeft = ModConstants.THROWS_PER_TARGET;
		this.throwCooldown = ModConstants.THROW_INTERVAL_TICKS;
	}

	@Override
	public void stop() {
		this.target = null;
		this.mob.getPausableMoveControl().resume();
	}

	@Override
	public void tick() {
		if (this.target == null) {
			return;
		}

		this.mob.getLookControl().setLookAt(this.target, 30.0F, 30.0F);
		this.throwCooldown--;

		if (this.throwCooldown <= TURN_TICKS && this.angleToTarget(this.mob.yBodyRot) > MAX_BODY_ANGLE) {
			this.mob.getPausableMoveControl().pauseAndFace(this.target);
		}

		if (this.throwCooldown <= 0 && this.angleToTarget(this.mob.getYHeadRot()) <= MAX_HEAD_ANGLE) {
			DiamondToss.toss(this.serverLevel(), this.mob, this.target);
			this.throwCooldown = ModConstants.THROW_INTERVAL_TICKS;
			this.mob.getPausableMoveControl().resume();

			if (--this.throwsLeft <= 0) {
				this.throwsLeft = ModConstants.THROWS_PER_TARGET;
				this.target = this.pickOtherTarget(this.target);
			}
		}
	}

	public @Nullable LivingEntity getTarget() {
		return this.target;
	}

	private boolean isLedByMob(LivingEntity entity) {
		return PandaEscort.isLedBy(entity, this.mob);
	}

	private ServerLevel serverLevel() {
		return (ServerLevel) this.mob.level();
	}

	private float angleToTarget(float yaw) {
		return Math.abs(Mth.wrapDegrees(PausableMoveControl.yawTo(this.mob, this.target) - yaw));
	}

	private @Nullable LivingEntity findNearestTarget() {
		return this.serverLevel().getNearestEntity(LivingEntity.class, this.targeting, this.mob,
				this.mob.getX(), this.mob.getEyeY(), this.mob.getZ(),
				this.mob.getBoundingBox().inflate(ModConstants.TARGET_RADIUS));
	}

	/** Случайная другая цель. Не ближайшая, иначе моб чередовал бы только двух ближайших. Если других нет, остаётся прежняя. */
	private LivingEntity pickOtherTarget(LivingEntity current) {
		ServerLevel level = this.serverLevel();
		List<LivingEntity> others = level.getEntitiesOfClass(LivingEntity.class,
				this.mob.getBoundingBox().inflate(ModConstants.TARGET_RADIUS),
				entity -> entity != current && this.targeting.test(this.mob, entity));
		return others.isEmpty() ? current : others.get(this.mob.getRandom().nextInt(others.size()));
	}
}

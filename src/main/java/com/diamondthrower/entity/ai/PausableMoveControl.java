package com.diamondthrower.entity.ai;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;

import javax.annotation.Nullable;

/**
 * Обычное движение, которое можно ненадолго приостановить, чтобы моб повернулся к цели всем телом.
 * Путь при этом не теряется: после паузы моб идёт дальше.
 */
public class PausableMoveControl extends MoveControl {
	private static final float TURN_DEGREES_PER_TICK = 15.0F;

	private @Nullable LivingEntity faceTarget;

	public PausableMoveControl(Mob mob) {
		super(mob);
	}

	public void pauseAndFace(LivingEntity target) {
		this.faceTarget = target;
	}

	public void resume() {
		this.faceTarget = null;
	}

	@Override
	public void tick() {
		if (this.faceTarget == null) {
			super.tick();
			return;
		}

		this.operation = MoveControl.Operation.WAIT;
		this.mob.setSpeed(0.0F);
		this.mob.setZza(0.0F);
		float yaw = Mth.approachDegrees(this.mob.yBodyRot, yawTo(this.mob, this.faceTarget), TURN_DEGREES_PER_TICK);
		this.mob.setYRot(yaw);
		this.mob.yBodyRot = yaw;
	}

	static float yawTo(LivingEntity from, LivingEntity to) {
		return (float) Math.toDegrees(Math.atan2(to.getZ() - from.getZ(), to.getX() - from.getX())) - 90.0F;
	}
}

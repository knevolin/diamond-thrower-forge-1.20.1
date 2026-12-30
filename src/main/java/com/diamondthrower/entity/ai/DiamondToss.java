package com.diamondthrower.entity.ai;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Бросок алмаза: обычный предмет с начальной скоростью. Урона нет, потому что предметы его не наносят. */
final class DiamondToss {
	// Физика ItemEntity: каждый тик vy -= 0.04, затем сдвиг, затем скорость * 0.98.
	private static final double GRAVITY = 0.04;
	private static final double DRAG = 0.98;

	private DiamondToss() {
	}

	static void toss(ServerLevel level, LivingEntity thrower, LivingEntity target) {
		Vec3 from = new Vec3(thrower.getX(), thrower.getEyeY() - 0.3, thrower.getZ());
		Vec3 to = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
		Vec3 velocity = velocityToHit(to.subtract(from));
		ItemEntity diamond = new ItemEntity(level, from.x, from.y, from.z, new ItemStack(Items.DIAMOND), velocity.x, velocity.y, velocity.z);
		diamond.setDefaultPickUpDelay();
		level.addFreshEntity(diamond);
	}

	/** Скорость, с которой предмет через заданное число тиков окажется ровно в точке offset. */
	private static Vec3 velocityToHit(Vec3 offset) {
		int ticks = 10 + (int) offset.horizontalDistance();
		double reach = 0.0; // путь за время полёта при начальной скорости 1
		double drop = 0.0; // падение за то же время из-за гравитации
		double speed = 1.0;
		double fallSpeed = 0.0;

		for (int i = 0; i < ticks; i++) {
			reach += speed;
			speed *= DRAG;
			fallSpeed += GRAVITY;
			drop += fallSpeed;
			fallSpeed *= DRAG;
		}

		return new Vec3(offset.x / reach, (offset.y + drop) / reach, offset.z / reach);
	}
}

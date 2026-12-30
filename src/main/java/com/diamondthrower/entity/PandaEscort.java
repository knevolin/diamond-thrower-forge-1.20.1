package com.diamondthrower.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.diamondthrower.ModConstants;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.animal.Panda;
import net.minecraft.world.level.NaturalSpawner;

import javax.annotation.Nullable;

/** Панды на поводке. Образец – ламы странствующего торговца. */
public final class PandaEscort {
	private static final int MAX_HEIGHT_DIFFERENCE = 2;
	/** Поводок рвётся на 10 блоках, поэтому дальше своих панд искать незачем. */
	private static final double SEARCH_RADIUS = 16.0;

	private PandaEscort() {
	}

	/** Ставит панд рядом с мобом. Если места не хватает, панд будет меньше: в стену их не ставим. */
	static void spawnFor(ServerLevel level, DiamondThrowerEntity owner) {
		for (Panda panda : placePandas(level, owner)) {
			panda.finalizeSpawn(level, level.getCurrentDifficultyAt(panda.blockPosition()), MobSpawnType.EVENT, null, null);

			if (level.addFreshEntity(panda)) {
				panda.setLeashedTo(owner, true);
			}
		}
	}

	/** Поместятся ли все панды, если моб появится в этой точке. В мир никто не добавляется. */
	public static boolean hasSpaceAt(ServerLevel level, BlockPos pos) {
		DiamondThrowerEntity owner = ModEntityTypes.DIAMOND_THROWER.get().create(level);

		if (owner == null) {
			return false;
		}

		owner.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		return placePandas(level, owner).size() == ModConstants.PANDA_COUNT;
	}

	/** Создаёт панд на подходящих местах, но ещё не добавляет их в мир. */
	private static List<Panda> placePandas(ServerLevel level, DiamondThrowerEntity owner) {
		List<Panda> pandas = new ArrayList<>();

		for (BlockPos pos : positionsAround(owner)) {
			if (pandas.size() == ModConstants.PANDA_COUNT) {
				break;
			}

			if (!isFree(level, pos)) {
				continue;
			}

			Panda panda = EntityType.PANDA.create(level);

			if (panda == null) {
				break;
			}

			panda.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, owner.getYRot(), 0.0F);

			// Между мобом и пандой не должно быть стены.
			if (owner.hasLineOfSight(panda)) {
				pandas.add(panda);
			}
		}

		return pandas;
	}

	/** Ведёт ли моб это существо на поводке. */
	public static boolean isLedBy(Entity entity, DiamondThrowerEntity owner) {
		return entity instanceof Mob led && led.getLeashHolder() == owner;
	}

	public static List<Panda> pandasOf(DiamondThrowerEntity owner) {
		return owner.level().getEntitiesOfClass(Panda.class, owner.getBoundingBox().inflate(SEARCH_RADIUS), panda -> isLedBy(panda, owner));
	}

	/** Самая дальняя панда, если она отстала слишком сильно. Иначе null. */
	public static @Nullable Panda findStraggler(DiamondThrowerEntity owner) {
		return pandasOf(owner).stream()
				.max(Comparator.comparingDouble(owner::distanceToSqr))
				.filter(farthest -> owner.distanceTo(farthest) > ModConstants.PANDA_WAIT_DISTANCE)
				.orElse(null);
	}

	/** Моб ушёл по таймеру: панды уходят вместе с ним, поводки не выпадают. */
	static void discardOf(DiamondThrowerEntity owner) {
		for (Panda panda : pandasOf(owner)) {
			panda.dropLeash(true, false);
			panda.discard();
		}
	}

	/** Все клетки вокруг моба в случайном порядке. */
	private static List<BlockPos> positionsAround(DiamondThrowerEntity owner) {
		int radius = ModConstants.PANDA_SPAWN_RADIUS;
		BlockPos center = owner.blockPosition();
		ObjectArrayList<BlockPos> positions = new ObjectArrayList<>();

		// immutable: betweenClosed отдаёт один и тот же изменяемый объект.
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -MAX_HEIGHT_DIFFERENCE, -radius), center.offset(radius, MAX_HEIGHT_DIFFERENCE, radius))) {
			positions.add(pos.immutable());
		}

		Util.shuffle(positions, owner.getRandom());
		return positions;
	}

	private static boolean isFree(ServerLevel level, BlockPos pos) {
		return NaturalSpawner.isSpawnPositionOk(SpawnPlacements.Type.ON_GROUND, level, pos, EntityType.PANDA)
				&& level.noCollision(EntityType.PANDA.getAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5));
	}
}

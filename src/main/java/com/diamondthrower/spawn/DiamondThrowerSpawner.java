package com.diamondthrower.spawn;

import com.diamondthrower.ModConstants;
import com.diamondthrower.entity.DiamondThrowerEntity;
import com.diamondthrower.entity.ModEntityTypes;
import com.diamondthrower.entity.PandaEscort;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

import javax.annotation.Nullable;

/** Появление моба в мире по образцу ванильного WanderingTraderSpawner. */
public final class DiamondThrowerSpawner {
	private DiamondThrowerSpawner() {
	}

	public static void initialize() {
		MinecraftForge.EVENT_BUS.addListener((TickEvent.LevelTickEvent event) -> {
			if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level) {
				tick(level);
			}
		});
	}

	/** Отличие от торговца: счётчик уменьшается каждый тик, а не раз в минуту, поэтому при перезаходе не теряется ничего. */
	public static void tick(ServerLevel level) {
		if (level.dimension() != Level.OVERWORLD || !isSpawningAllowed(level)) {
			return;
		}

		SpawnerData data = SpawnerData.get(level.getServer());
		data.setSpawnDelay(data.spawnDelay() - 1);

		if (data.spawnDelay() > 0) {
			return;
		}

		data.setSpawnDelay(ModConstants.SPAWN_INTERVAL_TICKS);

		if (rollChance(data, level.getRandom())) {
			Player player = level.getRandomPlayer();

			// Как у торговца: если живых игроков нет, шанс сбрасывается.
			if (player == null || rollOneIn(level.getRandom()) && spawnNear(level, player) != null) {
				data.setSpawnChance(ModConstants.SPAWN_CHANCE_MIN);
			}
		}
	}

	/** Попытка для отладочной команды: без проверки шанса, счётчик не меняется. */
	public static @Nullable DiamondThrowerEntity forceSpawn(ServerLevel overworld) {
		Player player = overworld.getRandomPlayer();
		return player == null ? null : spawnNear(overworld, player);
	}

	/** Те же правила мира, что управляют торговцем. */
	private static boolean isSpawningAllowed(ServerLevel level) {
		GameRules rules = level.getGameRules();
		return rules.getBoolean(GameRules.RULE_DOMOBSPAWNING) && rules.getBoolean(GameRules.RULE_DO_TRADER_SPAWNING);
	}

	/** Бросок шанса. Сам шанс заранее растёт для следующей попытки. */
	public static boolean rollChance(SpawnerData data, RandomSource random) {
		int chance = data.spawnChance();
		data.setSpawnChance(Mth.clamp(chance + ModConstants.SPAWN_CHANCE_INCREASE, ModConstants.SPAWN_CHANCE_MIN, ModConstants.SPAWN_CHANCE_MAX));
		return random.nextInt(100) <= chance;
	}

	public static boolean rollOneIn(RandomSource random) {
		return random.nextInt(ModConstants.SPAWN_ONE_IN) == 0;
	}

	private static @Nullable DiamondThrowerEntity spawnNear(ServerLevel level, Player player) {
		BlockPos pos = findPosition(level, player.blockPosition());

		if (pos == null || level.getBiome(pos).is(BiomeTags.WITHOUT_WANDERING_TRADER_SPAWNS)) {
			return null;
		}

		DiamondThrowerEntity mob = ModEntityTypes.DIAMOND_THROWER.get().spawn(level, pos, MobSpawnType.EVENT);

		if (mob != null) {
			mob.setDespawnDelay(ModConstants.LIFETIME_TICKS);
		}

		return mob;
	}

	/**
	 * Место на поверхности: твёрдый безопасный блок снизу, без жидкости и с местом для моба.
	 * Сначала ищем место, где поместятся и панды. Если такого нет, берём первое подходящее самому мобу.
	 */
	private static @Nullable BlockPos findPosition(ServerLevel level, BlockPos center) {
		RandomSource random = level.getRandom();
		int radius = ModConstants.SPAWN_RADIUS;
		BlockPos crampedPlace = null;

		for (int i = 0; i < ModConstants.SPAWN_POSITION_ATTEMPTS; i++) {
			int dx = random.nextInt(radius * 2 + 1) - radius;
			int dz = random.nextInt(radius * 2 + 1) - radius;

			// Торговец ищет в квадрате, где до угла 68 блоков; нам нужен круг.
			if (dx * dx + dz * dz > radius * radius) {
				continue;
			}

			int x = center.getX() + dx;
			int z = center.getZ() + dz;
			BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);

			if (NaturalSpawner.isSpawnPositionOk(SpawnPlacements.Type.ON_GROUND, level, pos, ModEntityTypes.DIAMOND_THROWER.get())
					&& level.noCollision(ModEntityTypes.DIAMOND_THROWER.get().getAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5))) {
				if (PandaEscort.hasSpaceAt(level, pos)) {
					return pos;
				}

				if (crampedPlace == null) {
					crampedPlace = pos;
				}
			}
		}

		return crampedPlace;
	}
}

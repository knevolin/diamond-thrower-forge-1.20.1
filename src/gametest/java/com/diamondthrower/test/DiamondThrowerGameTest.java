package com.diamondthrower.test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.diamondthrower.DiamondThrowerMod;
import com.diamondthrower.entity.DiamondThrowerEntity;
import com.diamondthrower.entity.ModEntityTypes;
import com.diamondthrower.entity.PandaEscort;
import com.diamondthrower.entity.ai.ThrowDiamondsGoal;
import com.diamondthrower.spawn.DiamondThrowerSpawner;
import com.diamondthrower.spawn.SpawnerData;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Panda;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Серверные тесты. Площадка начинается с y = 1, поэтому пол на 1, мобы на 2. */
@GameTestHolder(DiamondThrowerMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class DiamondThrowerGameTest {
	@GameTest(template = "empty", timeoutTicks = 700)
	public static void doesNotDrown(GameTestHelper helper) {
		room(helper, Blocks.WATER);
		DiamondThrowerEntity mob = helper.spawn(ModEntityTypes.DIAMOND_THROWER.get(), 3, 2, 3);
		helper.runAfterDelay(600, () -> {
			check(mob.isAlive() && mob.getHealth() == mob.getMaxHealth(), "mob must not take drowning damage");
			helper.succeed();
		});
	}

	@GameTest(template = "empty", timeoutTicks = 300)
	public static void walksAroundWall(GameTestHelper helper) {
		room(helper, Blocks.AIR);

		for (int x = 1; x <= 5; x++) {
			helper.setBlock(new BlockPos(x, 2, 4), Blocks.STONE);
			helper.setBlock(new BlockPos(x, 3, 4), Blocks.STONE);
		}

		DiamondThrowerEntity mob = helper.spawnWithNoFreeWill(ModEntityTypes.DIAMOND_THROWER.get(), 2, 2, 2);
		Vec3 goal = helper.absoluteVec(new Vec3(2.5, 2.0, 6.5));
		helper.runAfterDelay(10, () -> check(mob.getNavigation().moveTo(goal.x, goal.y, goal.z, 1.0), "path must exist"));
		helper.succeedWhen(() -> check(mob.position().distanceTo(goal) < 1.5, "mob must walk around the wall, distance " + mob.position().distanceTo(goal)));
	}

	/** Себе подобные и стойка для брони – не цели; свинья – цель, пока она ближе 16 блоков. */
	@GameTest(template = "empty", timeoutTicks = 200)
	public static void choosesValidTargets(GameTestHelper helper) {
		room(helper, Blocks.AIR);
		DiamondThrowerEntity mob = helper.spawn(ModEntityTypes.DIAMOND_THROWER.get(), 2, 2, 2);
		helper.spawnWithNoFreeWill(ModEntityTypes.DIAMOND_THROWER.get(), 4, 2, 2);
		helper.spawn(EntityType.ARMOR_STAND, 2, 2, 4);
		helper.runAfterDelay(40, () -> {
			check(targetOf(mob) == null, "own kind and armor stand must be ignored, got " + targetOf(mob));
			LivingEntity pig = helper.spawnWithNoFreeWill(EntityType.PIG, 5, 2, 5);
			pig.setNoGravity(true);
			helper.runAfterDelay(30, () -> {
				check(targetOf(mob) == pig, "pig must become the target, got " + targetOf(mob) + ", mob " + mob.position() + " alive " + mob.isAlive() + ", pig " + pig.position() + " alive " + pig.isAlive() + ", sees " + mob.hasLineOfSight(pig) + ", room " + helper.absolutePos(BlockPos.ZERO));
				pig.setPos(pig.getX(), pig.getY() + 20.0, pig.getZ());
				helper.runAfterDelay(30, () -> {
					check(targetOf(mob) == null, "pig 20 blocks away must be dropped");
					helper.succeed();
				});
			});
		});
	}

	/** Интервал, точность, отсутствие урона и смена цели после 5 бросков. */
	@GameTest(template = "empty", timeoutTicks = 600)
	public static void throwsDiamonds(GameTestHelper helper) {
		room(helper, Blocks.AIR);
		LivingEntity first = helper.spawnWithNoFreeWill(EntityType.PIG, 2, 2, 4);
		LivingEntity second = helper.spawnWithNoFreeWill(EntityType.PIG, 6, 2, 6);
		DiamondThrowerEntity mob = helper.spawn(ModEntityTypes.DIAMOND_THROWER.get(), 2, 2, 1);
		AABB area = new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(9.0);
		List<Long> ticks = new ArrayList<>();
		List<LivingEntity> targets = new ArrayList<>();
		Map<UUID, Double> closest = new LinkedHashMap<>();
		Map<UUID, LivingEntity> aimedAt = new HashMap<>();
		LivingEntity[] lastTarget = new LivingEntity[1];
		helper.onEachTick(() -> {
			for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, area)) {
				if (item.tickCount <= 1 && !aimedAt.containsKey(item.getUUID()) && item.distanceTo(mob) < 3.0F) {
					check(item.getItem().is(Items.DIAMOND) && item.getItem().getCount() == 1, "must throw one diamond");
					ticks.add(helper.getTick());
					targets.add(lastTarget[0]);
					aimedAt.put(item.getUUID(), lastTarget[0]);
				}

				LivingEntity aim = aimedAt.get(item.getUUID());

				if (aim != null) {
					closest.merge(item.getUUID(), Math.sqrt(aim.getBoundingBox().distanceToSqr(item.position())), Math::min);
				}
			}

			lastTarget[0] = targetOf(mob);

			if (ticks.size() < 11) {
				return;
			}

			for (int i = 1; i < ticks.size(); i++) {
				long gap = ticks.get(i) - ticks.get(i - 1);
				check(gap >= 40 && gap <= 45, "throw interval must be 40 ticks, got " + ticks);
			}

			LivingEntity other = targets.get(0) == first ? second : first;
			check(targets.subList(0, 5).stream().allMatch(t -> t == targets.get(0)) && targets.subList(5, 10).stream().allMatch(t -> t == other), "target must change after 5 throws");
			check(closest.values().stream().limit(10).allMatch(d -> d < 0.5), "diamonds must reach the target, misses " + closest.values());
			check(first.getHealth() == first.getMaxHealth() && second.getHealth() == second.getMaxHealth(), "no damage allowed");
			helper.succeed();
		});
	}

	/** Расчётное среднее для шансов торговца – 14.1 попытки. */
	@GameTest(template = "empty")
	public static void spawnChancesMatchTrader(GameTestHelper helper) {
		RandomSource random = RandomSource.create(1);
		int attempts = 0;

		for (int i = 0; i < 20000; i++) {
			SpawnerData data = new SpawnerData();
			boolean spawned = false;

			while (!spawned) {
				attempts++;
				spawned = DiamondThrowerSpawner.rollChance(data, random) && DiamondThrowerSpawner.rollOneIn(random);
			}
		}

		double average = attempts / 20000.0;
		check(average > 13.6 && average < 14.7, "average attempts must be about 14.1, got " + average);
		helper.succeed();
	}

	/** Две панды на поводке, моб в них не бросает; по истечении срока уходят все, поводки не выпадают. */
	@GameTest(template = "empty", timeoutTicks = 300)
	public static void leadsPandasAndLeavesWithThem(GameTestHelper helper) {
		DiamondThrowerEntity mob = spawnWithPandas(helper);
		List<Panda> pandas = PandaEscort.pandasOf(mob);
		helper.runAfterDelay(100, () -> {
			check(pandas.size() == 2 && PandaEscort.pandasOf(mob).size() == 2, "two pandas must be led, got " + PandaEscort.pandasOf(mob).size());
			check(pandas.stream().allMatch(p -> p.getHealth() == p.getMaxHealth()), "pandas must not be hurt");
			check(!(targetOf(mob) instanceof Panda), "own panda must not be a target");
			mob.setDespawnDelay(5);
			helper.runAfterDelay(20, () -> {
				check(mob.isRemoved() && pandas.stream().allMatch(Panda::isRemoved), "pandas must leave with the mob");
				check(leads(helper) == 0, "no leads must be dropped");
				helper.succeed();
			});
		});
	}

	/** Убитый моб: панды остаются живыми и свободными. */
	@GameTest(template = "empty", timeoutTicks = 200)
	public static void pandasStayWhenMobDies(GameTestHelper helper) {
		DiamondThrowerEntity mob = spawnWithPandas(helper);
		List<Panda> pandas = PandaEscort.pandasOf(mob);
		helper.runAfterDelay(20, mob::kill);
		helper.runAfterDelay(60, () -> {
			check(pandas.size() == 2 && pandas.stream().allMatch(p -> p.isAlive() && !p.isLeashed()), "pandas must stay free");
			check(leads(helper) == 2, "two leads must drop, got " + leads(helper));
			helper.succeed();
		});
	}

	/** В тесной яме места нет: моб появляется один. */
	@GameTest(template = "empty", timeoutTicks = 100)
	public static void noPandasWithoutSpace(GameTestHelper helper) {
		room(helper, Blocks.STONE);
		helper.setBlock(new BlockPos(3, 2, 3), Blocks.AIR);
		helper.setBlock(new BlockPos(3, 3, 3), Blocks.AIR);
		DiamondThrowerEntity mob = ModEntityTypes.DIAMOND_THROWER.get().spawn(helper.getLevel(), helper.absolutePos(new BlockPos(3, 2, 3)), MobSpawnType.SPAWN_EGG);
		helper.runAfterDelay(20, () -> {
			check(mob.isAlive() && PandaEscort.pandasOf(mob).isEmpty(), "no pandas in a wall");
			helper.succeed();
		});
	}

	/** Меч есть у нового моба, у моба из старого сохранения и после обычной загрузки; второй не появляется. */
	@GameTest(template = "empty", timeoutTicks = 100)
	public static void alwaysHasStoneSword(GameTestHelper helper) {
		DiamondThrowerEntity mob = spawnWithPandas(helper);
		check(mob.getMainHandItem().is(Items.STONE_SWORD) && mob.getOffhandItem().isEmpty(), "new mob must hold a sword, got " + mob.getMainHandItem());
		mob.getMainHandItem().setDamageValue(7);
		CompoundTag saved = mob.saveWithoutId(new CompoundTag());
		DiamondThrowerEntity loaded = ModEntityTypes.DIAMOND_THROWER.get().create(helper.getLevel());
		loaded.load(saved);
		check(loaded.getMainHandItem().is(Items.STONE_SWORD) && loaded.getMainHandItem().getDamageValue() == 7, "saved sword must be kept");
		mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		CompoundTag old = mob.saveWithoutId(new CompoundTag());
		DiamondThrowerEntity fromOldWorld = ModEntityTypes.DIAMOND_THROWER.get().create(helper.getLevel());
		fromOldWorld.load(old);
		check(fromOldWorld.getMainHandItem().is(Items.STONE_SWORD), "mob from an old world must get a sword");
		helper.succeed();
	}

	/** Никого не трогает первым, обидчика убивает, во время боя не бросает, после боя бросает снова. Панды целы. */
	@GameTest(template = "empty", timeoutTicks = 600)
	public static void defendsAgainstMob(GameTestHelper helper) {
		DiamondThrowerEntity mob = spawnWithPandas(helper);
		List<Panda> pandas = PandaEscort.pandasOf(mob);
		LivingEntity bystander = helper.spawnWithNoFreeWill(EntityType.PIG, 1, 2, 1);
		Husk husk = helper.spawnWithNoFreeWill(EntityType.HUSK, 6, 2, 6);
		float[] firstBlow = new float[1];
		// Все шаги планируются сразу: onEachTick внутри runAfterDelay заставляет движок тестов повторить шаг.
		helper.onEachTick(() -> {
			if (firstBlow[0] == 0.0F && husk.getHealth() < husk.getMaxHealth()) {
				firstBlow[0] = husk.getMaxHealth() - husk.getHealth();
			}
		});
		helper.runAfterDelay(60, () -> {
			check(husk.getHealth() == husk.getMaxHealth() && mob.getTarget() == null, "must not attack first, target " + mob.getTarget());
			husk.doHurtTarget(mob);
		});
		helper.runAfterDelay(65, () -> check(mob.getTarget() == husk && targetOf(mob) == null, "must defend and stop throwing"));
		helper.succeedWhen(() -> {
			check(husk.isDeadOrDying() && husk.getKillCredit() == mob, "attacker must be killed by the mob, health " + husk.getHealth());
			// Урон 5, броня кадавра забирает часть.
			check(firstBlow[0] > 4.0F && firstBlow[0] <= 5.0F, "blow must be about 5, got " + firstBlow[0]);
			check(mob.getTarget() == null && targetOf(mob) != null, "must calm down and throw again");
			check(bystander.getHealth() == bystander.getMaxHealth(), "bystander must not be hurt");
			check(pandas.stream().allMatch(p -> p.getHealth() == p.getMaxHealth()), "own pandas must not be hurt");
		});
	}

	/** Стрелок далеко: моб переключается на того, кто бьёт вблизи. */
	@GameTest(template = "empty", timeoutTicks = 200)
	public static void switchesToCloserAttacker(GameTestHelper helper) {
		room(helper, Blocks.AIR);
		DiamondThrowerEntity mob = helper.spawn(ModEntityTypes.DIAMOND_THROWER.get(), 2, 2, 2);
		mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
		// Иначе удар отбросит неподвижного моба, и он не дотянется.
		mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
		Husk far = helper.spawnWithNoFreeWill(EntityType.HUSK, 6, 2, 6);
		Husk near = helper.spawnWithNoFreeWill(EntityType.HUSK, 3, 2, 2);
		Arrow arrow = new Arrow(helper.getLevel(), far);
		// Не на нулевом тике: ванильная цель считает такой удар уже учтённым.
		helper.runAfterDelay(5, () -> mob.hurt(mob.damageSources().arrow(arrow, far), 1.0F));
		helper.runAfterDelay(15, () -> check(mob.getTarget() == far, "shooter must become the enemy, got " + mob.getTarget()));
		helper.runAfterDelay(30, () -> near.doHurtTarget(mob));
		helper.runAfterDelay(40, () -> check(mob.getTarget() == near, "closer attacker must become the enemy, got " + mob.getTarget()));
		helper.runAfterDelay(100, () -> {
			check(near.getHealth() < near.getMaxHealth() && far.getHealth() == far.getMaxHealth(), "closer attacker must be hit, near " + near.getHealth() + " at " + mob.distanceTo(near) + ", far " + far.getHealth());
			helper.succeed();
		});
	}

	/** До обидчика не добраться: через 15 секунд моб успокаивается и снова бросает алмазы. */
	@GameTest(template = "empty", timeoutTicks = 600)
	public static void calmsDown(GameTestHelper helper) {
		room(helper, Blocks.AIR);
		DiamondThrowerEntity mob = helper.spawn(ModEntityTypes.DIAMOND_THROWER.get(), 2, 2, 2);
		mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
		Husk far = helper.spawnWithNoFreeWill(EntityType.HUSK, 6, 2, 6);
		helper.runAfterDelay(5, () -> mob.hurt(mob.damageSources().mobAttack(far), 1.0F));
		helper.runAfterDelay(250, () -> check(mob.getTarget() == far, "must stay alert, got " + mob.getTarget()));
		helper.runAfterDelay(480, () -> {
			check(mob.getTarget() == null && targetOf(mob) == far, "must calm down and throw diamonds");
			helper.succeed();
		});
	}

	private static DiamondThrowerEntity spawnWithPandas(GameTestHelper helper) {
		room(helper, Blocks.AIR);
		return ModEntityTypes.DIAMOND_THROWER.get().spawn(helper.getLevel(), helper.absolutePos(new BlockPos(3, 2, 3)), MobSpawnType.SPAWN_EGG);
	}

	private static int leads(GameTestHelper helper) {
		AABB area = new AABB(helper.absolutePos(BlockPos.ZERO), helper.absolutePos(new BlockPos(8, 8, 8)));
		return helper.getLevel().getEntitiesOfClass(ItemEntity.class, area, i -> i.getItem().is(Items.LEAD)).size();
	}

	private static LivingEntity targetOf(DiamondThrowerEntity mob) {
		return mob.goalSelector.getAvailableGoals().stream().map(g -> g.getGoal())
				.filter(ThrowDiamondsGoal.class::isInstance).map(ThrowDiamondsGoal.class::cast)
				.findFirst().orElseThrow().getTarget();
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new GameTestAssertException(message);
		}
	}

	private static void room(GameTestHelper helper, Block filling) {
		// Над площадкой тестового мира висит гравий и может осыпаться в комнату, поэтому сначала убираем его.
		for (BlockPos pos : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(-1, 1, -1)), helper.absolutePos(new BlockPos(8, 260, 8)))) {
			if (helper.getLevel().getBlockState(pos).getBlock() instanceof FallingBlock) {
				helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
			}
		}

		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				boolean wall = x == 0 || z == 0 || x == 7 || z == 7;
				helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);

				for (int y = 2; y <= 5; y++) {
					helper.setBlock(new BlockPos(x, y, z), wall ? Blocks.STONE : y <= 4 ? filling : Blocks.AIR);
				}
			}
		}
	}
}

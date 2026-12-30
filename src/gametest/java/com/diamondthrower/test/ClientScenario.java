package com.diamondthrower.test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.function.BooleanSupplier;

import com.diamondthrower.DiamondThrowerMod;
import com.diamondthrower.ModConstants;
import com.diamondthrower.entity.DiamondThrowerEntity;
import com.diamondthrower.entity.ModEntityTypes;
import com.diamondthrower.entity.PandaEscort;
import com.diamondthrower.spawn.DiamondThrowerSpawner;
import com.diamondthrower.spawn.SpawnerData;
import com.mojang.logging.LogUtils;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.slf4j.Logger;

/** Сценарий для настоящего клиента. Включается переменной DT_CLIENT_TEST при запуске runClient: 1 – всё, flat, terrain или defense – одна часть. */
@Mod.EventBusSubscriber(modid = DiamondThrowerMod.MOD_ID, value = Dist.CLIENT)
public final class ClientScenario {
	private static final Logger LOGGER = LogUtils.getLogger();
	private static final Minecraft MC = Minecraft.getInstance();
	private static boolean started;

	private ClientScenario() {
	}

	@SubscribeEvent
	public static void onScreen(ScreenEvent.Opening event) {
		if (System.getProperty("dt.clientTest") != null && !started) {
			started = true;
			Thread thread = new Thread(ClientScenario::runSafely, "dt-client-test");
			thread.setDaemon(true);
			thread.start();
		}
	}

	private static void runSafely() {
		try {
			run();
			LOGGER.info("DT RESULT OK");
		} catch (Throwable error) {
			LOGGER.error("DT RESULT FAILED", error);
		}

		MC.execute(MC::stop);
	}

	private static void run() throws Exception {
		waitFor(() -> MC.getOverlay() == null && MC.screen != null, 60);
		onClient(() -> {
			MC.options.pauseOnLostFocus = false;
			return null;
		});
		// Части независимы: их можно запускать одновременно в разных папках игры (DT_RUN_DIR).
		String part = System.getProperty("dt.clientTest");
		String id = "dt-" + System.currentTimeMillis();

		if (part.equals("1") || part.equals("defense")) {
			defense(id + "-d-n");
		}

		if (part.equals("1") || part.equals("flat")) {
			flatWorld(id);
		}

		if (part.equals("1") || part.equals("terrain")) {
			terrain(id);
		}
	}

	private static void flatWorld(String id) throws Exception {
		createWorld(id, true);

		// Настоящий правый клик яйцом по земле.
		command("time set noon");
		command("item replace entity @s weapon.mainhand with diamond_thrower:diamond_thrower_spawn_egg");
		command("tp @s ~ ~ ~ 0 40");
		sleepTicks(20);
		onClient(() -> {
			KeyMapping.click(MC.options.keyUse.getKey());
			return null;
		});
		sleepTicks(20);
		check(mobs().size() == 1 && ledPandas() == 2, "egg must spawn one mob with two pandas, got " + mobs().size() + " and " + ledPandas());
		command("tp @s ~ ~ ~-7 0 10");
		sleepTicks(20);
		screenshot("forge-pandas.png");
		// Панды рядом, но алмазы получает игрок.
		command("gamemode survival");
		command("clear @s");
		sleepTicks(300);
		int fromLeader = onServer(s -> player(s).getInventory().countItem(Items.DIAMOND));
		LOGGER.info("DT with pandas: picked {}, led {}", fromLeader, ledPandas());
		check(fromLeader >= 3, "player must get diamonds despite pandas, got " + fromLeader);
		command("gamemode creative");
		clearMobs();
		command("tp @s ~ ~ ~ 0 5");
		sleepTicks(30);

		// Броски в игрока в выживании.
		command("gamemode survival");
		command("clear @s");
		command("summon diamond_thrower:diamond_thrower ~ ~ ~7 {Attributes:[{Name:\"generic.movement_speed\",Base:0.0}]}");
		sleepTicks(20);
		waitFor(() -> onServer(s -> !s.overworld().getEntities(net.minecraft.world.entity.EntityType.ITEM, e -> e.tickCount >= 6).isEmpty()), 15);
		screenshot("forge-throw.png");
		sleepTicks(200);
		int picked = onServer(s -> player(s).getInventory().countItem(Items.DIAMOND));
		float health = onServer(s -> player(s).getHealth());
		LOGGER.info("DT picked {}, health {}", picked, health);
		check(picked >= 4 && health == 20.0F, "diamonds must arrive without damage");
		clearMobs();
		sleepTicks(30);

		// Появление: команда из чата и обычный путь.
		for (int i = 0; i < 10; i++) {
			command("diamond_thrower spawn");
			sleepTicks(2);
		}

		sleepTicks(10);
		double farthest = onServer(s -> s.overworld().getEntities(ModEntityTypes.DIAMOND_THROWER.get(), Entity::isAlive).stream()
				.mapToDouble(m -> Math.hypot(m.getX() - player(s).getX(), m.getZ() - player(s).getZ())).max().orElse(99));
		check(mobs().size() == 10 && farthest <= 52.0, "10 forced spawns nearby, got " + mobs().size() + " at " + farthest);
		int attempts = onServer(s -> {
			int n = 0;

			while (s.overworld().getEntities(ModEntityTypes.DIAMOND_THROWER.get(), Entity::isAlive).size() == 10 && n < 500) {
				n++;
				SpawnerData.get(s).setSpawnDelay(1);
				DiamondThrowerSpawner.tick(s.overworld());
			}

			return n;
		});
		LOGGER.info("DT regular spawn after {} attempts, farthest forced {}", attempts, farthest);
		check(mobs().size() == 11, "regular spawn must work");
		command("summon diamond_thrower:diamond_thrower ~ ~ ~3");
		sleepTicks(100);

		// Перезаход в мир.
		int ledBefore = ledPandas();
		int timerBefore = onServer(s -> SpawnerData.get(s).spawnDelay());
		Map<UUID, Integer> livesBefore = lives();
		leaveWorld();
		onClient(() -> {
			MC.createWorldOpenFlows().loadLevel(new TitleScreen(), id);
			return null;
		});
		waitInWorld();
		int timerAfter = onServer(s -> SpawnerData.get(s).spawnDelay());
		Map<UUID, Integer> livesAfter = lives();
		LOGGER.info("DT reopen: timer {} -> {}, lives {} -> {}", timerBefore, timerAfter, livesBefore.values(), livesAfter.values());
		check(timerBefore < ModConstants.SPAWN_INTERVAL_TICKS - 50 && timerAfter <= timerBefore, "timer must survive");
		check(mobs().stream().allMatch(m -> m.getMainHandItem().is(Items.STONE_SWORD)), "swords must survive reopening");
		check(livesAfter.containsValue(0) && livesAfter.entrySet().stream().allMatch(e -> e.getValue() <= livesBefore.get(e.getKey())), "lifetimes must survive");
		sleepTicks(60);
		int ledAfter = ledPandas();
		LOGGER.info("DT reopen: pandas led {} -> {}, leads dropped {}", ledBefore, ledAfter, leadItems());
		check(ledBefore >= 20 && ledAfter == ledBefore, "leashes must survive reopening");
		UUID leaving = livesAfter.entrySet().stream().filter(e -> e.getValue() > 0).findFirst().orElseThrow().getKey();
		command("data merge entity " + leaving + " {DespawnDelay:100}");
		sleepTicks(160);
		check(!lives().containsKey(leaving) && lives().containsValue(0), "only the expired mob must leave");
		leaveWorld();
	}

	/** Обычный мир: 20 мобов, движение и время тика. */
	private static void terrain(String id) throws Exception {
		createWorld(id + "-n", false);
		command("time set noon");
		command("spreadplayers ~ ~ 0 1 false @s");

		for (int i = 0; i < 20; i++) {
			command("diamond_thrower spawn");
			sleepTicks(1);
		}

		// Место случайное, поэтому встаём туда, где мобов рядом больше всего. Не внутрь моба: иначе ему некуда повернуться.
		onServer(s -> {
			List<? extends DiamondThrowerEntity> all = s.overworld().getEntities(ModEntityTypes.DIAMOND_THROWER.get(), Entity::isAlive);
			DiamondThrowerEntity middle = all.stream().max(java.util.Comparator.comparingLong(m -> all.stream().filter(o -> o.distanceTo(m) < 24).count())).orElseThrow();
			player(s).teleportTo(middle.getX() + 1.3, middle.getY() + 1.0, middle.getZ());
			return null;
		});
		sleepTicks(60);
		Map<UUID, Vec3> start = positions();
		int ledStart = ledPandas();
		List<String> pandaCounts = onServer(s -> s.overworld().getEntities(ModEntityTypes.DIAMOND_THROWER.get(), Entity::isAlive).stream()
				.map(m -> PandaEscort.pandasOf(m).size() + " on " + m.getBlockStateOn().getBlock() + " player " + (int) m.distanceTo(player(s))).toList());
		LOGGER.info("DT panda counts {}", pandaCounts);
		// Дальше 32 блоков от игрока игра сама останавливает прогулки мобов.
		List<UUID> near = onServer(s -> s.overworld().getEntities(ModEntityTypes.DIAMOND_THROWER.get(), m -> m.distanceTo(player(s)) < 28).stream().map(Entity::getUUID).toList());
		Map<UUID, Double> moved = new HashMap<>();

		for (int i = 0; i < 24; i++) {
			sleepTicks(50);
			LOGGER.info("DT longest leash {}", leashDistances().stream().map(d -> Double.parseDouble(d.replace(',', '.'))).max(Double::compare).orElse(0.0));
			positions().forEach((key, pos) -> moved.merge(key, pos.distanceTo(start.get(key)), Math::max));
		}

		LOGGER.info("DT movement: alive {}/{}, farthest {}, server tick {} ms, fps {}", positions().size(), start.size(),
				moved.values().stream().map(d -> String.format("%.1f", d)).toList(), onServer(MinecraftServer::getAverageTickTime), onClient(MC::getFps));
		LOGGER.info("DT leashes in terrain: {} -> {}, leads dropped {}", ledStart, ledPandas(), leadItems());
		LOGGER.info("DT leash distances {}", leashDistances());
		check(ledStart >= 38 && ledPandas() >= ledStart - 1, "leashes must hold while walking");
		LOGGER.info("DT near mobs moved {}", near.stream().map(moved::get).toList());
		List<String> stuck = onServer(s -> near.stream().filter(key -> moved.get(key) <= 1.0)
				.map(key -> (DiamondThrowerEntity) s.overworld().getEntity(key))
				.map(m -> m.blockPosition().toShortString() + " in " + m.getFeetBlockState().getBlock() + " on " + m.getBlockStateOn().getBlock() + " idle " + m.getNoActionTime()
						+ " player " + m.distanceTo(player(s)) + " enemy " + m.getTarget() + " path " + m.getNavigation().getPath() + " leashes " + PandaEscort.pandasOf(m).size()
						+ " goals " + m.goalSelector.getRunningGoals().map(g -> g.getGoal().getClass().getSimpleName()).toList()
						+ " around " + net.minecraft.core.Direction.Plane.HORIZONTAL.stream().map(d -> m.level().getBlockState(m.blockPosition().relative(d)).getBlock() + "/" + m.level().getBlockState(m.blockPosition().relative(d).above()).getBlock()).toList()).toList());
		LOGGER.info("DT stuck {}", stuck);
		check(near.size() >= 5, "too few mobs near the player: " + near.size());
		check(start.size() == 20 && near.stream().allMatch(id2 -> moved.get(id2) > 1.0), "all mobs must move");
		MC.execute(() -> {
			MC.getLanguageManager().setSelected("ru_ru");
			MC.reloadResourcePacks();
		});
		Thread.sleep(2000);
		waitFor(() -> MC.getOverlay() == null, 60);
		command("diamond_thrower spawn");
		command("item replace entity @s weapon.mainhand with diamond_thrower:diamond_thrower_spawn_egg");
		sleepTicks(10);
		screenshot("forge-russian.png");
		onClient(() -> {
			MC.getLanguageManager().setSelected("en_us");
			return null;
		});
		leaveWorld();
	}

	/** Настоящий удар игрока, ответ мечом, погоня с пандами и бой с кадавром. */
	private static void defense(String id) throws Exception {
		createWorld(id, true);
		// Слизни плоского мира сами бьют игрока и мешают понять, чей это урон.
		command("gamerule doMobSpawning false");
		command("kill @e[type=!player]");
		command("time set noon");
		command("gamemode survival");
		sleepTicks(40);
		command("kill @e[type=!player]");
		command("effect give @s instant_health 1 5");
		sleepTicks(10);
		command("tp @s ~ ~ ~ 0 5");
		command("summon diamond_thrower:diamond_thrower ~ ~ ~2 {Rotation:[180f,0f],Attributes:[{Name:\"generic.movement_speed\",Base:0.0}]}");
		sleepTicks(20);
		screenshot("forge-sword.png");
		// Дальше моб должен подойти сам: мечом он достаёт примерно на 1,4 блока.
		command("attribute @e[type=diamond_thrower:diamond_thrower,limit=1] minecraft:generic.movement_speed base set 0.25");
		sleepTicks(2);
		float before = onServer(s -> player(s).getHealth());
		onClient(() -> {
			KeyMapping.click(MC.options.keyAttack.getKey());
			return null;
		});
		waitForSwing();
		screenshot("forge-swing.png");
		sleepTicks(20);
		float after = onServer(s -> player(s).getHealth());
		String source = onServer(s -> String.valueOf(player(s).getLastDamageSource().getEntity()));
		LOGGER.info("DT defense: player health {} -> {}, by {}", before, after, source);
		check(before == 20.0F && after < before && source.contains("DiamondThrowerEntity"), "mob must hit the player back, and only after being hit");
		clearMobs();
		command("effect give @s instant_health 1 5");

		// Обидчик далеко: шесть мобов гонятся за ним, но панд не теряют.
		for (int i = 0; i < 6; i++) {
			command("summon diamond_thrower:diamond_thrower ~" + (i * 5 - 12) + " ~ ~2");
		}

		sleepTicks(20);
		int led = ledPandas();
		Map<UUID, Vec3> start = positions();
		onServer(s -> {
			s.overworld().getEntities(ModEntityTypes.DIAMOND_THROWER.get(), Entity::isAlive)
					.forEach(m -> m.hurt(m.damageSources().playerAttack(player(s)), 1.0F));
			return null;
		});
		command("tp @s ~ ~ ~-25");
		Map<UUID, Double> chased = new HashMap<>();
		double longest = 0;

		for (int i = 0; i < 60; i++) {
			sleepTicks(5);
			positions().forEach((key, pos) -> chased.merge(key, pos.distanceTo(start.get(key)), Math::max));
			longest = Math.max(longest, leashDistances().stream().mapToDouble(d -> Double.parseDouble(d.replace(',', '.'))).max().orElse(0));
		}

		LOGGER.info("DT chase: moved {}, led {} -> {}, leash max {}, leads dropped {}", chased.values(), led, ledPandas(), longest, leadItems());
		check(chased.size() == 6 && chased.values().stream().allMatch(d -> d > 8.0) && led == 12 && ledPandas() == 12, "mobs must chase and keep pandas");
		clearMobs();
		command("effect give @s instant_health 1 5");

		// Кадавр нападает на моба сам. Игрок стоит рядом в выживании, и моб не должен его задеть.
		command("summon diamond_thrower:diamond_thrower ~ ~ ~5");
		command("summon husk ~3 ~ ~5 {PersistenceRequired:1b}");
		sleepTicks(20);
		onServer(s -> {
			DiamondThrowerEntity mob = s.overworld().getEntities(ModEntityTypes.DIAMOND_THROWER.get(), Entity::isAlive).get(0);
			s.overworld().getEntities(EntityType.HUSK, Entity::isAlive).forEach(h -> {
				h.targetSelector.removeAllGoals(goal -> true);
				h.setTarget(mob);
			});
			return null;
		});
		waitForSwing();
		screenshot("forge-husk.png");

		for (int i = 0; i < 15 && onServer(s -> !s.overworld().getEntities(EntityType.HUSK, Entity::isAlive).isEmpty()); i++) {
			String state = onServer(ClientScenario::fighters);
			LOGGER.info("DT fight: {}", state);
			sleepTicks(20);
		}

		String end = onServer(s -> fighters(s) + " player " + player(s).getHealth() + " by " + player(s).getLastDamageSource());
		LOGGER.info("DT fight end: {}", end);
		check(mobs().size() == 1 && onServer(s -> s.overworld().getEntities(EntityType.HUSK, Entity::isAlive).isEmpty()), "mob must win against a husk");
		leaveWorld();
	}

	private static String fighters(MinecraftServer server) {
		StringBuilder text = new StringBuilder();
		server.overworld().getAllEntities().forEach(e -> {
			if (e instanceof net.minecraft.world.entity.Mob m && (m instanceof DiamondThrowerEntity || m.getType() == EntityType.HUSK)) {
				text.append(String.format("%s hp %.1f at %.1f from player, target %s; ", m.getName().getString(), m.getHealth(), m.distanceTo(player(server)),
						m.getTarget() == null ? "none" : m.getTarget().getName().getString()));
			}
		});
		return text.toString();
	}

	/** Взмах мечом виден на клиенте. */
	private static void waitForSwing() throws Exception {
		waitFor(() -> MC.level.getEntitiesOfClass(DiamondThrowerEntity.class, MC.player.getBoundingBox().inflate(12)).stream().anyMatch(m -> m.attackAnim > 0.1F), 15);
	}

	private static void createWorld(String id, boolean flat) throws Exception {
		MC.execute(() -> MC.createWorldOpenFlows().createFreshLevel(id,
				new LevelSettings(id, GameType.CREATIVE, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
				new WorldOptions(42L, true, false),
				access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(flat ? WorldPresets.FLAT : WorldPresets.NORMAL).value().createWorldDimensions()));
		waitInWorld();
	}

	private static void waitInWorld() throws Exception {
		waitFor(() -> MC.level != null && MC.player != null && MC.screen == null, 120);
		sleepTicks(60);
	}

	private static void leaveWorld() throws Exception {
		onClient(() -> {
			MC.level.disconnect();
			MC.clearLevel(new GenericDirtMessageScreen(Component.literal("saving")));
			MC.setScreen(new TitleScreen());
			return null;
		});
		sleepTicks(20);
	}

	private static List<? extends DiamondThrowerEntity> mobs() throws Exception {
		return onServer(s -> s.overworld().getEntities(ModEntityTypes.DIAMOND_THROWER.get(), Entity::isAlive));
	}

	private static void clearMobs() throws Exception {
		command("kill @e[type=diamond_thrower:diamond_thrower]");
		command("kill @e[type=panda]");
		sleepTicks(30);
		command("kill @e[type=item]");
		sleepTicks(5);
	}

	private static int ledPandas() {
		return leashDistances().size();
	}

	private static List<String> leashDistances() {
		return onServer(s -> s.overworld().getEntities(EntityType.PANDA, p -> p.getLeashHolder() instanceof DiamondThrowerEntity).stream()
				.map(p -> String.format("%.1f", p.distanceTo(p.getLeashHolder()))).toList());
	}

	private static int leadItems() {
		return onServer(s -> s.overworld().getEntities(EntityType.ITEM, i -> i.getItem().is(Items.LEAD)).size());
	}

	private static Map<UUID, Integer> lives() throws Exception {
		Map<UUID, Integer> result = new HashMap<>();
		mobs().forEach(m -> result.put(m.getUUID(), m.getDespawnDelay()));
		return result;
	}

	private static Map<UUID, Vec3> positions() throws Exception {
		Map<UUID, Vec3> result = new HashMap<>();
		mobs().forEach(m -> result.put(m.getUUID(), m.position()));
		return result;
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().get(0);
	}

	private static void command(String command) throws Exception {
		onClient(() -> {
			MC.player.connection.sendCommand(command);
			return null;
		});
	}

	private static void screenshot(String name) throws Exception {
		onClient(() -> {
			Screenshot.grab(MC.gameDirectory, name, MC.getMainRenderTarget(), message -> LOGGER.info("DT screenshot {}", message.getString()));
			return null;
		});
		sleepTicks(10);
	}

	private static void sleepTicks(int ticks) throws InterruptedException {
		Thread.sleep(ticks * 50L);
	}

	private interface ServerCall<T> {
		T apply(MinecraftServer server);
	}

	private static <T> T onServer(ServerCall<T> call) {
		MinecraftServer server = MC.getSingleplayerServer();
		return server.submit(() -> call.apply(server)).join();
	}

	private static <T> T onClient(Callable<T> call) throws Exception {
		return MC.submit(() -> {
			try {
				return call.call();
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		}).join();
	}

	private static void waitFor(BooleanSupplier condition, int seconds) throws Exception {
		for (int i = 0; i < seconds * 10; i++) {
			if (MC.submit(condition::getAsBoolean).join()) {
				return;
			}

			Thread.sleep(100);
		}

		throw new AssertionError("timeout");
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}

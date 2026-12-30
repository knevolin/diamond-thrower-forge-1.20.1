package com.diamondthrower.spawn;

import com.diamondthrower.ModConstants;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Состояние появления, которое хранится в папке мира: data/diamond_thrower_spawner.dat. */
public class SpawnerData extends SavedData {
	private static final String FILE_NAME = "diamond_thrower_spawner";

	private int spawnDelay = ModConstants.SPAWN_INTERVAL_TICKS;
	private int spawnChance = ModConstants.SPAWN_CHANCE_MIN;

	public static SpawnerData get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(SpawnerData::load, SpawnerData::new, FILE_NAME);
	}

	private static SpawnerData load(CompoundTag tag) {
		SpawnerData data = new SpawnerData();
		data.spawnDelay = tag.getInt("spawn_delay");
		data.spawnChance = tag.getInt("spawn_chance");
		return data;
	}

	@Override
	public CompoundTag save(CompoundTag tag) {
		tag.putInt("spawn_delay", this.spawnDelay);
		tag.putInt("spawn_chance", this.spawnChance);
		return tag;
	}

	/** Тиков до следующей попытки. */
	public int spawnDelay() {
		return this.spawnDelay;
	}

	public void setSpawnDelay(int spawnDelay) {
		this.spawnDelay = spawnDelay;
		this.setDirty();
	}

	public int spawnChance() {
		return this.spawnChance;
	}

	public void setSpawnChance(int spawnChance) {
		this.spawnChance = spawnChance;
		this.setDirty();
	}
}

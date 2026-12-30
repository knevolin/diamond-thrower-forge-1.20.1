package com.diamondthrower.command;

import com.diamondthrower.entity.DiamondThrowerEntity;
import com.diamondthrower.spawn.DiamondThrowerSpawner;
import com.diamondthrower.spawn.SpawnerData;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;

/** Отладочная команда /diamond_thrower spawn: попытка появления со 100% шансом. Нужны права оператора. */
public final class DiamondThrowerCommand {
	private DiamondThrowerCommand() {
	}

	public static void initialize() {
		MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> event.getDispatcher().register(
				Commands.literal("diamond_thrower")
						.requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("spawn").executes(c -> spawn(c.getSource())))));
	}

	private static int spawn(CommandSourceStack source) {
		DiamondThrowerEntity mob = DiamondThrowerSpawner.forceSpawn(source.getServer().overworld());

		if (mob == null) {
			source.sendFailure(Component.translatable("commands.diamond_thrower.spawn.failure"));
			return 0;
		}

		int delay = SpawnerData.get(source.getServer()).spawnDelay();
		source.sendSuccess(() -> Component.translatable("commands.diamond_thrower.spawn.success",
				mob.getBlockX(), mob.getBlockY(), mob.getBlockZ(), delay), true);
		return 1;
	}
}

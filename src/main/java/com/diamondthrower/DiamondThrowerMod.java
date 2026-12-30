package com.diamondthrower;

import com.diamondthrower.command.DiamondThrowerCommand;
import com.diamondthrower.entity.ModEntityTypes;
import com.diamondthrower.item.ModItems;
import com.diamondthrower.spawn.DiamondThrowerSpawner;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/** Точка входа для Forge: выполняется и на клиенте, и на сервере. */
@Mod(DiamondThrowerMod.MOD_ID)
public class DiamondThrowerMod {
	public static final String MOD_ID = "diamond_thrower";

	// get() вместо параметра конструктора: так мод запускается и на более ранних сборках Forge 47.
	@SuppressWarnings("removal")
	public DiamondThrowerMod() {
		IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
		ModEntityTypes.initialize(modBus);
		ModItems.initialize(modBus);
		DiamondThrowerSpawner.initialize();
		DiamondThrowerCommand.initialize();
	}
}

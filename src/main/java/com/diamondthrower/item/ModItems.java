package com.diamondthrower.item;

import com.diamondthrower.DiamondThrowerMod;
import com.diamondthrower.entity.ModEntityTypes;

import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
	/** Forge подкрашивает яйцо этими цветами. Белый оставляет нашу текстуру без изменений. */
	private static final int NO_TINT = 0xFFFFFF;

	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, DiamondThrowerMod.MOD_ID);

	public static final RegistryObject<Item> DIAMOND_THROWER_SPAWN_EGG = ITEMS.register("diamond_thrower_spawn_egg",
			() -> new ForgeSpawnEggItem(ModEntityTypes.DIAMOND_THROWER, NO_TINT, NO_TINT, new Item.Properties()));

	private ModItems() {
	}

	public static void initialize(IEventBus modBus) {
		ITEMS.register(modBus);
		modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
			if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
				event.accept(DIAMOND_THROWER_SPAWN_EGG);
			}
		});
	}
}

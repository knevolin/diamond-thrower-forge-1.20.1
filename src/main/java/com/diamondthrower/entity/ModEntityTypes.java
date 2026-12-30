package com.diamondthrower.entity;

import com.diamondthrower.DiamondThrowerMod;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** В Forge регистрация отложенная: RegistryObject похож на Lazy&lt;T&gt; в C#, значение доступно через get(). */
public final class ModEntityTypes {
	private static final DeferredRegister<EntityType<?>> TYPES =
			DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, DiamondThrowerMod.MOD_ID);

	// MISC: моб не занимает лимит естественного спавна животных и монстров.
	public static final RegistryObject<EntityType<DiamondThrowerEntity>> DIAMOND_THROWER = TYPES.register("diamond_thrower",
			() -> EntityType.Builder.<DiamondThrowerEntity>of(DiamondThrowerEntity::new, MobCategory.MISC)
					.sized(0.6F, 1.95F)
					.clientTrackingRange(10)
					.build("diamond_thrower"));

	private ModEntityTypes() {
	}

	public static void initialize(IEventBus modBus) {
		TYPES.register(modBus);
		modBus.addListener((EntityAttributeCreationEvent event) ->
				event.put(DIAMOND_THROWER.get(), DiamondThrowerEntity.createAttributes().build()));
	}
}

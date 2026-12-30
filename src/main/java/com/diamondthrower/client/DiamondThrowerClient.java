package com.diamondthrower.client;

import com.diamondthrower.DiamondThrowerMod;
import com.diamondthrower.entity.ModEntityTypes;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Forge загружает этот класс только на клиенте. */
@Mod.EventBusSubscriber(modid = DiamondThrowerMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class DiamondThrowerClient {
	private DiamondThrowerClient() {
	}

	@SubscribeEvent
	public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerEntityRenderer(ModEntityTypes.DIAMOND_THROWER.get(), DiamondThrowerRenderer::new);
	}
}

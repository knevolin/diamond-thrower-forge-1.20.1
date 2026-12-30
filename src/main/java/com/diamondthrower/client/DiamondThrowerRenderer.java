package com.diamondthrower.client;

import com.diamondthrower.DiamondThrowerMod;
import com.diamondthrower.entity.DiamondThrowerEntity;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Ванильная модель гуманоида (геометрия зомби, 64x64) со своей текстурой. */
public class DiamondThrowerRenderer extends HumanoidMobRenderer<DiamondThrowerEntity, HumanoidModel<DiamondThrowerEntity>> {
	@SuppressWarnings("removal")
	private static final ResourceLocation TEXTURE =
			new ResourceLocation(DiamondThrowerMod.MOD_ID, "textures/entity/diamond_thrower.png");

	public DiamondThrowerRenderer(EntityRendererProvider.Context context) {
		super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE)), 0.5F);
	}

	@Override
	public ResourceLocation getTextureLocation(DiamondThrowerEntity entity) {
		return TEXTURE;
	}
}

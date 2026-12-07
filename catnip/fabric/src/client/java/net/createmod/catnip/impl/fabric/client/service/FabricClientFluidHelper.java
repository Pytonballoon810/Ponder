package net.createmod.catnip.impl.fabric.client.service;

import net.minecraft.client.renderer.block.BlockAndTintGetter;

import org.jspecify.annotations.Nullable;

import net.createmod.catnip.api.client.platform.ClientFluidHelper;
import net.fabricmc.fabric.api.transfer.v1.client.fluid.FluidVariantRendering;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.TypedInstance;
import net.minecraft.world.level.material.Fluid;

public final class FabricClientFluidHelper implements ClientFluidHelper {
	@Override
	public int getColor(TypedInstance<Fluid> fluid, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos) {
		return FluidVariantRendering.getColor((FluidVariant) fluid, level, pos);
	}

	@Override
	@Nullable
	public TextureAtlasSprite getStillTexture(TypedInstance<Fluid> fluid) {
		// vanilla's fluid model, as NeoForgeClientFluidHelper does; Fabric API no longer offers fluid sprites
		FluidModel model = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(fluid.typeHolder().value().defaultFluidState());
		return model.stillMaterial().sprite();
	}
}

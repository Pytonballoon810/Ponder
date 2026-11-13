package net.createmod.ponder.impl.client.mixin;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;

@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
	// 26.3 already has a public getHoveredSlot() on AbstractContainerScreen, so an accessor with that
	// name clashes with it (the mixin fails to apply); use a prefixed name bound to the field instead.
	@Accessor("hoveredSlot")
	@Nullable
	Slot ponder$getHoveredSlot();
}

package net.createmod.ponder.testmod.gametest.window.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.platform.Window;

import net.createmod.ponder.testmod.gametest.window.TestWindowPlacement;

/**
 * Test client only (ponder-testmod-gametest.mixins.json in the gametest source set): see {@link TestWindowPlacement}.
 * The window is created hidden, placed before Minecraft's first setMode() applies its position, and shown
 * without activation when that first setMode() returns. Size and every later setMode() stay Minecraft's.
 */
@Mixin(Window.class)
abstract class TestWindowMixin {
    @Shadow @Final private long handle;
    @Shadow private int x;
    @Shadow private int y;
    @Shadow private int windowedX;
    @Shadow private int windowedY;
    @Shadow private int windowedWidth;
    @Shadow private int windowedHeight;
    @Shadow private boolean fullscreenRequested;

    @Unique
    private boolean ponder$placed;

    @ModifyArg(method = "createWindow", at = @At(value = "INVOKE",
            target = "Lcom/mojang/renderpearl/api/device/GpuBackend;createWindow(Ljava/lang/String;IIJ)J"), index = 3)
    private long ponder$createHidden(long flags) {
        return TestWindowPlacement.creationFlags(flags);
    }

    @Inject(method = "setMode", at = @At("HEAD"))
    private void ponder$placeBeforeFirstMode(CallbackInfo info) {
        if (ponder$placed || fullscreenRequested) {
            return;
        }
        int[] position = TestWindowPlacement.position(windowedWidth, windowedHeight);
        if (position != null) {
            x = windowedX = position[0];
            y = windowedY = position[1];
        }
    }

    @Inject(method = "setMode", at = @At("RETURN"))
    private void ponder$showAfterFirstMode(CallbackInfo info) {
        if (ponder$placed) {
            return;
        }
        ponder$placed = true;
        TestWindowPlacement.show(handle, windowedWidth, windowedHeight);
    }
}

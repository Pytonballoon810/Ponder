package net.createmod.catnip.api.client.gui.render.pip;

import org.joml.Matrix3x2f;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

import net.createmod.catnip.api.client.gui.ILightingSettings;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public record GuiBlockModelRenderState(
	BlockState state,
	@Nullable BlockEntity blockEntity,
	Matrix3x2f pose, // the element's 2D pose; the picture is drawn at x0..y1 under it
	int color,
	int x0, int y0,
	int x1, int y1,
	float scale, @Nullable ScreenRectangle scissorArea, @Nullable ScreenRectangle bounds,
	// model space (one unit = one block) to GUI space relative to pose, with scale and 3D rotation, as on 1.21.1
	Matrix4f transform,
	// applied on the render thread before drawing
	ILightingSettings lighting
) implements PictureInPictureRenderState {
	/// Draws the unrotated model filling the rectangle (the 26.1 signature).
	public GuiBlockModelRenderState(BlockState state, @Nullable BlockEntity blockEntity, Matrix3x2f pose, int color, int x0, int y0, int x1, int y1, float scale, @Nullable ScreenRectangle scissorArea, @Nullable ScreenRectangle bounds) {
		this(state, blockEntity, pose, color, x0, y0, x1, y1, scale, scissorArea, bounds, new Matrix4f().translate(x0, y1, 0).scale(x1 - x0, y0 - y1, x1 - x0), ILightingSettings.ITEMS_3D);
	}
}

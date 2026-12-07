package net.createmod.catnip.impl.client.gui.element.pip;

import org.joml.Matrix3x2fc;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.gui.navigation.ScreenRectangle;

/// Places a block, fluid or block entity drawn by a GUI picture-in-picture renderer the way 1.21.1 placed it
/// in the GUI: `transform` maps model space (one unit = one block) into GUI space relative to the element's
/// 2D pose, including scale and 3D rotation. The picture's rectangle (x0, y0)-(x1, y1) is chosen to contain
/// the block in any rotation, so animated rotations keep one texture size.
public final class GuiPipTransform {
	/// how far beyond the unit cube a model may reach and still be drawn completely, in blocks
	private static final float MODEL_MARGIN = 0.25f;

	private GuiPipTransform() {}

	/// @return x0, y0, x1, y1 of the picture in GUI coordinates, relative to the element's 2D pose
	public static int[] pictureRectangle(Matrix4fc transform, Vector3f rotationCenter) {
		Vector3f center = transform.transformPosition(rotationCenter, new Vector3f());
		float scale = transform.getScale(new Vector3f()).x;

		float reach = 0;
		for (int corner = 0; corner < 8; corner++) {
			float cx = ((corner & 1) == 0 ? -MODEL_MARGIN : 1 + MODEL_MARGIN) - rotationCenter.x;
			float cy = ((corner & 2) == 0 ? -MODEL_MARGIN : 1 + MODEL_MARGIN) - rotationCenter.y;
			float cz = ((corner & 4) == 0 ? -MODEL_MARGIN : 1 + MODEL_MARGIN) - rotationCenter.z;
			reach = Math.max(reach, (float) Math.sqrt(cx * cx + cy * cy + cz * cz));
		}
		reach *= scale;

		return new int[] {
			(int) Math.floor(center.x - reach), (int) Math.floor(center.y - reach),
			(int) Math.ceil(center.x + reach), (int) Math.ceil(center.y + reach)
		};
	}

	/// @return the screen area the picture covers, as vanilla's blits compute it
	public static @Nullable ScreenRectangle bounds(int x0, int y0, int x1, int y1, Matrix3x2fc pose, @Nullable ScreenRectangle scissor) {
		ScreenRectangle bounds = new ScreenRectangle(x0, y0, x1 - x0, y1 - y0).transformMaxBounds(pose);
		return scissor != null ? scissor.intersection(bounds) : bounds;
	}

	/// Replaces the pose the picture-in-picture renderer prepared (origin at the bottom centre of the texture)
	/// with one that maps the element's GUI coordinates onto the texture, then applies `transform`.
	public static void apply(PoseStack poseStack, Matrix4fc transform, int x0, int y0) {
		// the renderer scales its pose by gui scale * state scale (always 1 here)
		float guiScale = poseStack.last().pose().m00();
		float centerZ = transform.transformPosition(0.5f, 0.5f, 0.5f, new Vector3f()).z;

		poseStack.setIdentity();
		poseStack.translate(-x0 * guiScale, -y0 * guiScale, -centerZ * guiScale);
		poseStack.scale(guiScale, guiScale, guiScale);
		poseStack.mulPose(new Matrix4f(transform));
	}
}

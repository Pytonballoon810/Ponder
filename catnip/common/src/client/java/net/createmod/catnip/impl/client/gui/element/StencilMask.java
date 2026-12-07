package net.createmod.catnip.impl.client.gui.element;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GlyphRenderState;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.util.ARGB;

/// Draws a stencil element in 26.x's deferred GUI, where render code only records render states and the
/// GL stencil buffer can no longer be set up around it.
///
/// Up to 26.1, `StencilElement` drew its stencil (text, an icon) into the stencil buffer and then drew the
/// element (usually a gradient) only where the stencil was set: the text or icon showed in the gradient's
/// colours. This reproduces that without a stencil buffer: the element is recorded into a scratch render state
/// and kept as coloured quads (the "paint"), the stencil is recorded into another, and each of the stencil's
/// quads (glyphs, blits) is submitted to the real render state with every vertex recoloured to the paint at
/// that point. Linear gradients are reproduced exactly, because vertex colours are interpolated linearly.
/// Where no paint lies under the stencil, it is transparent, as it was outside the element before.
///
/// Differences: the stencil's texture colour is multiplied with the paint (a white or grey icon is tinted,
/// not replaced), and a stencil vertex outside the paint fades its quad out instead of cutting it sharply.
public final class StencilMask {
	/// how far, in GUI pixels, a stencil vertex may lie outside the paint and still take its edge colour
	/// (glyph quads reach past the text width that text gradients are sized to, twice as far on 2x titles)
	private static final float EDGE_TOLERANCE = 8.0f;

	private StencilMask() {}

	public static void submit(GuiGraphicsExtractor graphics, Consumer<GuiGraphicsExtractor> stencil, Consumer<GuiGraphicsExtractor> element) {
		Paint paint = Paint.record(record(graphics, element));
		if (paint.isEmpty()) {
			return;
		}

		GuiRenderState stencilState = record(graphics, stencil);
		@Nullable ScreenRectangle scissor = graphics.scissorStack.peek();

		stencilState.forEachElement(state -> graphics.guiRenderState.addGuiElement(
			new Masked(state, paint, scissor, clip(state.bounds(), scissor))
		), GuiRenderState.TraverseRange.ALL);

		stencilState.forEachText(text -> {
			@Nullable ScreenRectangle bounds = clip(text.bounds(), scissor);
			text.ensurePrepared().visit(new Font.GlyphVisitor() {
				@Override
				public void acceptRenderable(TextRenderable renderable) {
					graphics.guiRenderState.addGuiElement(new Masked(new GlyphRenderState(text.pose, renderable, null), paint, scissor, bounds));
				}
			});
		});
	}

	/// Runs a render callback against a scratch render state, with the same pose as `graphics`.
	private static GuiRenderState record(GuiGraphicsExtractor graphics, Consumer<GuiGraphicsExtractor> renderer) {
		GuiRenderState state = new GuiRenderState();
		GuiGraphicsExtractor scratch = new GuiGraphicsExtractor(Minecraft.getInstance(), state, -1, -1);
		scratch.pose().set(graphics.pose());
		renderer.accept(scratch);
		return state;
	}

	private static @Nullable ScreenRectangle clip(@Nullable ScreenRectangle bounds, @Nullable ScreenRectangle scissor) {
		if (bounds == null || scissor == null) {
			return bounds;
		}
		return scissor.intersection(bounds);
	}

	/// A stencil render state whose vertex colours are replaced by the paint.
	private record Masked(GuiElementRenderState stencil, Paint paint, @Nullable ScreenRectangle scissorArea,
						  @Nullable ScreenRectangle bounds) implements GuiElementRenderState {
		@Override
		public void buildVertices(VertexConsumer consumer) {
			stencil.buildVertices(new PaintingConsumer(consumer, paint));
		}

		@Override
		public RenderPipeline pipeline() {
			return stencil.pipeline();
		}

		@Override
		public TextureSetup textureSetup() {
			return stencil.textureSetup();
		}
	}

	/// The element's coloured quads in GUI coordinates, topmost last.
	private record Paint(List<Quad> quads) {
		static Paint record(GuiRenderState state) {
			QuadCollector collector = new QuadCollector();
			state.forEachElement(element -> element.buildVertices(collector), GuiRenderState.TraverseRange.ALL);
			return new Paint(collector.quads);
		}

		boolean isEmpty() {
			return quads.isEmpty();
		}

		/// @return the colour at a point, transparent where there is no paint
		int colorAt(float x, float y) {
			for (int i = quads.size() - 1; i >= 0; i--) {
				int color = quads.get(i).colorAt(x, y);
				if (color != 0) {
					return color;
				}
			}
			return 0;
		}
	}

	/// A parallelogram from vertices 0, 1, 3 (as every GUI quad drawn under an affine pose is), with a
	/// colour per vertex.
	private record Quad(float[] xs, float[] ys, int[] colors) {
		int colorAt(float x, float y) {
			float ax = xs[1] - xs[0], ay = ys[1] - ys[0];
			float bx = xs[3] - xs[0], by = ys[3] - ys[0];
			float det = ax * by - ay * bx;
			if (Math.abs(det) < 1e-6f) {
				return 0;
			}

			float px = x - xs[0], py = y - ys[0];
			float s = (px * by - py * bx) / det;
			float t = (ax * py - ay * px) / det;
			float cs = Math.clamp(s, 0f, 1f);
			float ct = Math.clamp(t, 0f, 1f);
			if (cs != s || ct != t) {
				float dx = (cs - s) * ax + (ct - t) * bx;
				float dy = (cs - s) * ay + (ct - t) * by;
				if (dx * dx + dy * dy > EDGE_TOLERANCE * EDGE_TOLERANCE) {
					return 0;
				}
			}

			int top = ARGB.srgbLerp(cs, colors[0], colors[1]);
			int bottom = ARGB.srgbLerp(cs, colors[3], colors[2]);
			int color = ARGB.srgbLerp(ct, top, bottom);
			// fully transparent paint still masks: keep it distinguishable from "no paint here"
			return color == 0 ? 0x00_000001 : color;
		}
	}

	/// Collects the positions and colours of quads; ignores everything else.
	private static final class QuadCollector extends PositionTracking {
		final List<Quad> quads = new ArrayList<>();
		private final float[] xs = new float[4];
		private final float[] ys = new float[4];
		private final int[] colors = new int[4];
		private int index = -1;

		@Override
		public VertexConsumer addVertex(float x, float y, float z) {
			index++;
			xs[index] = x;
			ys[index] = y;
			colors[index] = 0xFF_FFFFFF;
			// the quad is emitted when its fourth vertex gets its colour
			return this;
		}

		@Override
		public VertexConsumer setColor(int color) {
			if (index >= 0) {
				colors[index] = color;
				if (index == 3) {
					quads.add(new Quad(xs.clone(), ys.clone(), colors.clone()));
					index = -1;
				}
			}
			return this;
		}
	}

	/// Passes vertices on with their colour replaced by the paint at their position; the stencil's alpha is kept
	/// as coverage.
	private static final class PaintingConsumer extends PositionTracking {
		private final VertexConsumer delegate;
		private final Paint paint;
		private float x, y;

		PaintingConsumer(VertexConsumer delegate, Paint paint) {
			this.delegate = delegate;
			this.paint = paint;
		}

		@Override
		public VertexConsumer addVertex(float x, float y, float z) {
			this.x = x;
			this.y = y;
			delegate.addVertex(x, y, z);
			return this;
		}

		@Override
		public VertexConsumer setColor(int color) {
			int painted = paint.colorAt(x, y);
			int alpha = ARGB.alpha(painted) * ARGB.alpha(color) / 255;
			delegate.setColor(ARGB.color(alpha, painted));
			return this;
		}

		@Override
		public VertexConsumer setUv(float u, float v) {
			delegate.setUv(u, v);
			return this;
		}

		@Override
		public VertexConsumer setUv1(int u, int v) {
			delegate.setUv1(u, v);
			return this;
		}

		@Override
		public VertexConsumer setUv2(int u, int v) {
			delegate.setUv2(u, v);
			return this;
		}

		@Override
		public VertexConsumer setUv3(float u, float v) {
			delegate.setUv3(u, v);
			return this;
		}

		@Override
		public VertexConsumer setNormal(float x, float y, float z) {
			delegate.setNormal(x, y, z);
			return this;
		}

		@Override
		public VertexConsumer setLineWidth(float width) {
			delegate.setLineWidth(width);
			return this;
		}
	}

	/// Base for the consumers above: routes the per-channel colour setter to the packed one, drops the rest.
	private abstract static class PositionTracking implements VertexConsumer {
		@Override
		public VertexConsumer setColor(int r, int g, int b, int a) {
			return setColor(ARGB.color(a, r, g, b));
		}

		@Override
		public VertexConsumer setUv(float u, float v) {
			return this;
		}

		@Override
		public VertexConsumer setUv1(int u, int v) {
			return this;
		}

		@Override
		public VertexConsumer setUv2(int u, int v) {
			return this;
		}

		@Override
		public VertexConsumer setUv3(float u, float v) {
			return this;
		}

		@Override
		public VertexConsumer setNormal(float x, float y, float z) {
			return this;
		}

		@Override
		public VertexConsumer setLineWidth(float width) {
			return this;
		}
	}
}

package net.createmod.catnip.api.client.gui.element;

import net.createmod.catnip.impl.client.gui.element.StencilMask;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/// Draws [#renderElement] only where [#renderStencil] draws: for example a gradient in the shape of a text.
/// Since 26.x renders the GUI deferred, this no longer uses the GL stencil buffer: see [StencilMask].
public interface StencilElement extends RenderElement {
	@Override
	default void submit(GuiGraphicsExtractor graphics) {
		graphics.pose().pushMatrix();
		transform(graphics);
		StencilMask.submit(graphics, this::renderStencil, this::renderElement);
		graphics.pose().popMatrix();
	}

	void renderStencil(GuiGraphicsExtractor graphics);

	void renderElement(GuiGraphicsExtractor graphics);

	default void transform(GuiGraphicsExtractor graphics) {
		graphics.pose().translate(getX(), getY());
	}

	/// No longer called: there is no stencil buffer to prepare in the deferred GUI. Kept so overrides compile.
	@Deprecated(forRemoval = true)
	default void prepareStencil(GuiGraphicsExtractor graphics) {}

	/// No longer called, see [#prepareStencil].
	@Deprecated(forRemoval = true)
	default void prepareElement(GuiGraphicsExtractor graphics) {}

	/// No longer called, see [#prepareStencil].
	@Deprecated(forRemoval = true)
	default void cleanUp(GuiGraphicsExtractor graphics) {}
}

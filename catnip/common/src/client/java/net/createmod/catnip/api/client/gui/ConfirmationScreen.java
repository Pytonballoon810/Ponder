package net.createmod.catnip.api.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.network.chat.CommonComponents;

import net.createmod.catnip.api.client.gui.element.BoxElement;
import net.createmod.catnip.api.client.gui.element.TextStencilElement;
import net.createmod.catnip.api.client.gui.widget.AbstractSimiWidget;
import net.createmod.catnip.api.client.gui.widget.BoxWidget;
import net.createmod.catnip.api.client.platform.ModClientHooksHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;

// FIXME: probably rewrite this, see what mechanisms vanilla has
public class ConfirmationScreen extends AbstractSimiScreen {
	private Screen source;
	private Consumer<Response> action = _success -> {
	};
	private final List<FormattedText> text = new ArrayList<>();
	private boolean centered = false;
	private int x;
	private int y;
	private int textWidth;
	private int textHeight;
	private boolean tristate;

	private BoxWidget confirm;
	private BoxWidget confirmDontSave;
	private BoxWidget cancel;
	private BoxElement textBackground;

	public ConfirmationScreen() {
		// FIXME: translation
		super(CommonComponents.EMPTY);
	}

	public enum Response {
		Confirm, ConfirmDontSave, Cancel
	}

	/*
	 * Removes text lines from the back of the list
	 * */
	public ConfirmationScreen removeTextLines(int amount) {
		if (amount > text.size())
			return clearText();

		text.subList(text.size() - amount, text.size()).clear();
		return this;
	}

	public ConfirmationScreen clearText() {
		this.text.clear();
		return this;
	}

	public ConfirmationScreen addText(FormattedText text) {
		this.text.add(text);
		return this;
	}

	public ConfirmationScreen withText(FormattedText text) {
		return clearText().addText(text);
	}

	public ConfirmationScreen at(int x, int y) {
		this.x = Math.max(x, 0);
		this.y = Math.max(y, 0);
		this.centered = false;
		return this;
	}

	public ConfirmationScreen centered() {
		this.centered = true;
		return this;
	}

	public ConfirmationScreen withAction(Consumer<Boolean> action) {
		this.action = r -> action.accept(r == Response.Confirm);
		return this;
	}

	public ConfirmationScreen withThreeActions(Consumer<Response> action) {
		this.action = action;
		this.tristate = true;
		return this;
	}

	public void open(Screen source) {
		this.source = source;
		Minecraft client = ModClientHooksHelper.INSTANCE.getMinecraftFromScreen(source);
		this.init(client.getWindow().getGuiScaledWidth(), client.getWindow().getGuiScaledHeight());
		this.minecraft.gui.setScreen(this);
	}

	@Override
	public void tick() {
		super.tick();
		source.tick();
	}

	@Override
	protected void init() {
		super.init();

		ArrayList<FormattedText> copy = new ArrayList<>(text);
		text.clear();
		copy.forEach(t -> text.addAll(font.getSplitter().splitLines(t, 300, Style.EMPTY)));

		textHeight = text.size() * (font.lineHeight + 1) + 4;
		textWidth = 300;

		if (centered) {
			x = width / 2 - textWidth / 2 - 2;
			y = height / 2 - textHeight / 2 - 16;
		} else {
			x = Math.max(0, x - textWidth / 2);
			y = Math.max(0, y -= textHeight);
		}

		if (x + textWidth > width) {
			x = width - textWidth;
		}

		if (y + textHeight + 30 > height) {
			y = height - textHeight - 30;
		}

		int buttonX = x + textWidth / 2 - 6 - (int) (70 * (tristate ? 1.5f : 1));

		TextStencilElement confirmText =
			new TextStencilElement(font, Component.translatable(tristate ? "catnip.ui.save_label" : "catnip.ui.confirm_label")).centered(true, true);
		confirm = new BoxWidget(buttonX, y + textHeight + 6, 70, 16).withCallback(() -> accept(Response.Confirm));
		confirm.showingElement(confirmText.withElementRenderer(BoxWidget.GRADIENT_FACTORY.apply(confirm)));
		addRenderableWidget(confirm);

		buttonX += 12 + 70;

		if (tristate) {
			TextStencilElement confirmDontSaveText =
				new TextStencilElement(font, Component.translatable("catnip.ui.dont_save_label")).centered(true, true);
			confirmDontSave =
				new BoxWidget(buttonX, y + textHeight + 6, 70, 16).withCallback(() -> accept(Response.ConfirmDontSave));
			confirmDontSave.showingElement(
				confirmDontSaveText.withElementRenderer(BoxWidget.GRADIENT_FACTORY.apply(confirmDontSave)));
			addRenderableWidget(confirmDontSave);
			buttonX += 12 + 70;
		}

		TextStencilElement cancelText = new TextStencilElement(font, Component.translatable("catnip.ui.cancel_label")).centered(true, true);
		cancel = new BoxWidget(buttonX, y + textHeight + 6, 70, 16)
			.withCallback(() -> accept(Response.Cancel));
		cancel.showingElement(cancelText.withElementRenderer(BoxWidget.GRADIENT_FACTORY.apply(cancel)));
		addRenderableWidget(cancel);

		textBackground = new BoxElement()
			.withBackground(BoxElement.COLOR_BACKGROUND_FLAT)
			.gradientBorder(AbstractSimiWidget.COLOR_DISABLED)
			.withBounds(width + 10, textHeight + 35)
			.at(-5, y - 5);

		if (text.size() == 1)
			x = (width - font.width(text.get(0))) / 2;
	}

	@Override
	public void onClose() {
		accept(Response.Cancel);
	}

	private void accept(Response success) {
		minecraft.gui.setScreen(source);
		action.accept(success);
	}

	/// The screen that opened this dialog stays visible behind it, darkened, as on 1.21.1.
	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		// mouse outside the screen, so the source shows no hover states or tooltips
		source.extractBackground(graphics, -1, -1, a);
		graphics.nextStratum();
		source.extractRenderState(graphics, -1, -1, a);
		graphics.nextStratum();
		graphics.fillGradient(0, 0, this.width, this.height, 0x70101010, 0x80101010);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		// text box first, so the buttons are drawn over it
		textBackground.submit(graphics);
		int offset = font.lineHeight + 1;
		int lineY = y - offset;

		for (FormattedText line : text) {
			lineY += offset;
			if (line == null)
				continue;
			graphics.text(font, line.getString(), x, lineY, 0xff_eaeaea, false);
		}

		super.extractRenderState(graphics, mouseX, mouseY, a);
	}

	@Override
	public void resize(int width, int height) {
		super.resize(width, height);
		source.resize(width, height);
	}

	@Override
	public boolean isPauseScreen() {
		return true;
	}
}

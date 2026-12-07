package net.createmod.ponder.testmod.gametest;

import net.createmod.catnip.api.client.gui.element.GuiGameElement;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;

/// Test client only: draws GUI game elements the way Create uses them (scaled and rotated blocks, a fluid,
/// an item), so a screenshot shows whether Catnip's GUI block rendering matches 1.21.1.
public final class RenderCheckScreen extends Screen {
	public RenderCheckScreen() {
		super(Component.literal("Ponder render check"));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);

		graphics.centeredText(this.font, "unrotated | rotate(30,225,0) | rotate(-30,45,0) | rotate(0,0,45)", this.width / 2, 10, 0xFFFFFFFF);

		int y = 40;
		GuiGameElement.of(Blocks.FURNACE.defaultBlockState()).scale(32).at(30, y).submit(graphics);
		GuiGameElement.of(Blocks.FURNACE.defaultBlockState()).rotate(30, 225, 0).scale(32).at(110, y).submit(graphics);
		GuiGameElement.of(Blocks.FURNACE.defaultBlockState()).rotate(-30, 45, 0).scale(32).at(190, y).submit(graphics);
		GuiGameElement.of(Blocks.FURNACE.defaultBlockState()).rotate(0, 0, 45).scale(32).at(270, y).submit(graphics);

		graphics.centeredText(this.font, "stairs rotateBlock(0,90,0) | water | lit campfire | item", this.width / 2, 100, 0xFFFFFFFF);

		y = 130;
		GuiGameElement.of(Blocks.OAK_STAIRS.defaultBlockState()).rotate(30, 225, 0).rotateBlock(0, 90, 0).scale(32).at(30, y).submit(graphics);
		GuiGameElement.of(Fluids.WATER).rotate(30, 225, 0).scale(32).at(110, y).submit(graphics);
		GuiGameElement.of(Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, true)).rotate(30, 225, 0).scale(32).at(190, y).submit(graphics);
		GuiGameElement.of(Items.SPYGLASS).scale(2).at(270, y).submit(graphics);
	}
}

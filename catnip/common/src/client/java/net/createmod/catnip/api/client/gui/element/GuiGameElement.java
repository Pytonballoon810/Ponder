package net.createmod.catnip.api.client.gui.element;

import java.util.Objects;

import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import net.createmod.catnip.api.client.gui.ILightingSettings;
import net.createmod.catnip.api.client.gui.UIRenderHelper;
import net.createmod.catnip.api.client.gui.render.pip.GuiBlockEntityRenderState;
import net.createmod.catnip.api.client.gui.render.pip.GuiBlockModelRenderState;
import net.createmod.catnip.api.client.gui.render.pip.GuiFluidStateRenderState;
import net.createmod.catnip.impl.client.gui.element.pip.GuiPipTransform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;

public class GuiGameElement {
    public static GuiRenderBuilder of(ItemStack stack) {
        return new GuiItemRenderBuilder(stack);
    }

    public static GuiRenderBuilder of(ItemLike itemProvider) {
        return new GuiItemRenderBuilder(itemProvider);
    }

    public static GuiRenderBuilder of(BlockState state) {
        return new GuiBlockStateRenderBuilder(state);
    }

    public static GuiRenderBuilder of(BlockState state, @Nullable BlockEntity blockEntity) {
        return new GuiBlockEntityRenderBuilder(state, blockEntity);
    }

    public static GuiRenderBuilder of(BlockEntity blockEntity) {
        return of(blockEntity.getBlockState(), blockEntity);
    }

    public static GuiRenderBuilder of(Fluid fluid) {
        return new GuiBlockStateRenderBuilder(
                fluid.defaultFluidState().createLegacyBlock().setValue(LiquidBlock.LEVEL, 0));
    }

    public abstract static class GuiRenderBuilder extends AbstractRenderElement {
        protected float xLocal, yLocal, zLocal;
        protected double xRot, yRot, zRot;
        protected double scale = 1;
        protected int color = 0xFFFFFF;
        protected Vector3f rotationOffset = new Vector3f();

        @Nullable
        protected ILightingSettings customLighting = null;

        public GuiRenderBuilder atLocal(float x, float y, float z) {
            this.xLocal = x;
            this.yLocal = y;
            this.zLocal = z;
            return this;
        }

        public GuiRenderBuilder rotate(double xRot, double yRot, double zRot) {
            this.xRot = xRot;
            this.yRot = yRot;
            this.zRot = zRot;
            return this;
        }

        public GuiRenderBuilder rotateBlock(double xRot, double yRot, double zRot) {
            return this.rotate(xRot, yRot, zRot)
                    .withRotationOffset(new Vector3f(0.5f, 0.5f, 0.5f));
        }

        public GuiRenderBuilder scale(double scale) {
            this.scale = scale;
            return this;
        }

        public GuiRenderBuilder color(int color) {
            this.color = color;
            return this;
        }

        public GuiRenderBuilder withRotationOffset(Vector2f offset) {
            return withRotationOffset(new Vector3f(offset.x, offset.y, 0));
        }

        public GuiRenderBuilder withRotationOffset(Vector3f offset) {
            this.rotationOffset = offset;
            return this;
        }

        public GuiRenderBuilder lighting(ILightingSettings lighting) {
            customLighting = lighting;
            return this;
        }

        protected void prepareMatrix(Matrix3x2fStack poseStack) {
            poseStack.pushMatrix();
            // RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            // RenderSystem.enableDepthTest();
            // RenderSystem.enableBlend();
            // RenderSystem.blendFunc(SourceFactor.SRC_ALPHA, DestFactor.ONE_MINUS_SRC_ALPHA);
            prepareLighting();
        }

        protected void transformMatrix(Matrix3x2fStack poseStack) {
			poseStack.translate(x, y);
			poseStack.scale((float) scale, (float) scale);
			poseStack.translate(xLocal, yLocal);
			UIRenderHelper.flipForGuiRender(poseStack);
			poseStack.translate(rotationOffset.x, rotationOffset.y);
			// TODO: how
//            poseStack.mulPose(Axis.ZP.rotationDegrees((float) zRot));
//            poseStack.mulPose(Axis.XP.rotationDegrees((float) xRot));
//            poseStack.mulPose(Axis.YP.rotationDegrees((float) yRot));
            poseStack.translate(-rotationOffset.x, -rotationOffset.y);
        }

        /// The 1.21.1 transform from model space (one unit = one block) to GUI space, relative to the current 2D
        /// pose: position, scale, then rotation around the rotation offset.
        protected Matrix4f modelTransform() {
            return new Matrix4f()
                .translate(x, y, z)
                .scale((float) scale)
                .translate(xLocal, yLocal, zLocal)
                .scale(1, -1, 1) // flipForGuiRender
                .translate(rotationOffset)
                .rotateZ((float) Math.toRadians(zRot))
                .rotateX((float) Math.toRadians(xRot))
                .rotateY((float) Math.toRadians(yRot))
                .translate(-rotationOffset.x, -rotationOffset.y, -rotationOffset.z);
        }

        protected void cleanUpMatrix(Matrix3x2fStack poseStack) {
            poseStack.popMatrix();
            cleanUpLighting();
        }

        protected void prepareLighting() {
            Objects.requireNonNullElse(customLighting, ILightingSettings.ITEMS_3D)
                    .apply();
        }

        protected void cleanUpLighting() {
            if (customLighting != null) {
                ILightingSettings.ITEMS_3D.apply();
            }
        }
    }

    protected static class GuiBlockModelRenderBuilder extends GuiRenderBuilder {
        protected BlockStateModel blockStateModel;
        protected BlockState blockState;

        @Nullable
        protected BlockEntity blockEntity;

        public GuiBlockModelRenderBuilder(
                BlockStateModel blockStateModel,
                @Nullable BlockState blockState,
                @Nullable BlockEntity blockEntity) {
            this.blockState = blockState == null ? Blocks.AIR.defaultBlockState() : blockState;
            this.blockStateModel = blockStateModel;
            this.blockEntity = blockEntity;
        }

        /// where the model is drawn: shared by the model, block entity and fluid pictures of one element
        protected Picture picture = Picture.NONE;

        @Override
        public void submit(GuiGraphicsExtractor graphics) {
			Matrix3x2f pose = new Matrix3x2f(graphics.pose());
			Matrix4f transform = modelTransform();
			int[] rect = GuiPipTransform.pictureRectangle(transform, rotationOffset);
			ScreenRectangle scissor = graphics.scissorStack.peek();
			ILightingSettings lighting = Objects.requireNonNullElse(customLighting, ILightingSettings.ITEMS_3D);
			picture = new Picture(pose, transform, rect[0], rect[1], rect[2], rect[3], scissor,
				GuiPipTransform.bounds(rect[0], rect[1], rect[2], rect[3], pose, scissor), lighting);

			submitModel(graphics);
        }

        protected void submitModel(GuiGraphicsExtractor graphics) {
			Picture p = picture;
			graphics.guiRenderState.addPicturesInPictureState(
				new GuiBlockModelRenderState(blockState, blockEntity, p.pose(), ARGB.color(255, color),
					p.x0(), p.y0(), p.x1(), p.y1(), 1, p.scissor(), p.bounds(), p.transform(), p.lighting())
			);
        }
    }

    /// Placement of a block element's pictures, see [GuiPipTransform].
    protected record Picture(Matrix3x2f pose, Matrix4f transform, int x0, int y0, int x1, int y1,
                             @Nullable ScreenRectangle scissor, @Nullable ScreenRectangle bounds, ILightingSettings lighting) {
        static final Picture NONE = new Picture(new Matrix3x2f(), new Matrix4f(), 0, 0, 0, 0, null, null, ILightingSettings.ITEMS_3D);

        Picture withLighting(ILightingSettings lighting) {
            return new Picture(pose, transform, x0, y0, x1, y1, scissor, bounds, lighting);
        }
    }

    public static class GuiBlockEntityRenderBuilder extends GuiBlockModelRenderBuilder {
        public GuiBlockEntityRenderBuilder(
                BlockState blockState, @Nullable BlockEntity blockEntity) {
            super(Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(blockState), blockState, blockEntity);
        }

        @Override
        protected void submitModel(GuiGraphicsExtractor graphics) {
            submitBlockEntity(graphics);

            super.submitModel(graphics);
        }

        private void submitBlockEntity(GuiGraphicsExtractor graphics) {
			if (blockEntity == null)
				return;

			BlockState stateBefore = blockEntity.getBlockState();
			blockEntity.setBlockState(this.blockState);
			net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState blockEntityRenderState = Minecraft.getInstance().getBlockEntityRenderDispatcher().tryExtractRenderState(blockEntity, Minecraft.getInstance().getDeltaTracker().getRealtimeDeltaTicks(), null, false);
			Picture p = picture;
			graphics.guiRenderState.addPicturesInPictureState(new GuiBlockEntityRenderState(blockEntityRenderState, p.pose(),
				p.x0(), p.y0(), p.x1(), p.y1(), 1, p.scissor(), p.bounds(), p.transform(), p.lighting()));
			blockEntity.setBlockState(stateBefore);
        }
    }

    public static class GuiBlockStateRenderBuilder extends GuiBlockModelRenderBuilder {
        public GuiBlockStateRenderBuilder(BlockState blockstate) {
            super(Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(blockstate), blockstate, null);
        }

        @Override
        protected void submitModel(GuiGraphicsExtractor graphics) {
            if (blockState.getBlock() instanceof BaseFireBlock) {
                picture = picture.withLighting(ILightingSettings.ITEMS_FLAT);
                super.submitModel(graphics);
                return;
            }

            super.submitModel(graphics);

            if (blockState.getFluidState().isEmpty()) return;

			Picture p = picture;
			graphics.guiRenderState.addPicturesInPictureState(new GuiFluidStateRenderState(blockState.getFluidState(), p.pose(),
				p.x0(), p.y0(), p.x1(), p.y1(), 1, p.scissor(), p.bounds(), p.transform(), p.lighting()));
        }
    }

    public static class GuiItemRenderBuilder extends GuiRenderBuilder {
        private final ItemStack stack;

        public GuiItemRenderBuilder(ItemStack stack) {
            this.stack = stack;
        }

        public GuiItemRenderBuilder(ItemLike provider) {
            this(new ItemStack(provider));
        }

        @Override
        public void submit(GuiGraphicsExtractor graphics) {
             Matrix3x2fStack poseStack = graphics.pose();
             prepareMatrix(poseStack);
             transformMatrix(poseStack);
			 graphics.item(this.stack, 0, 0);
             cleanUpMatrix(poseStack);
        }
    }
}

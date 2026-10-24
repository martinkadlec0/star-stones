package net.harou.starstones.client;

import java.util.stream.IntStream;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.harou.starstones.address.Address;
import net.harou.starstones.block.StarstoneBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the address glyphs on the sides of the upper half: the first letter faces north, then east, south and west.
 */
public class StarstoneRenderer implements BlockEntityRenderer<StarstoneBlockEntity, StarstoneRenderer.RenderState> {

	private static final Direction[] SIDES = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };
	// Middle of the glyph panels on the upper pillar (see the models), and the distance of their faces from the centre
	private static final float GLYPH_Y = 1 + 5 / 16f;
	private static final float FACE_OFFSET = 5 / 16f + .002f;
	private static final float GLYPH_SCALE = 6 / 16f / 8;
	// Made once: every visible stone draws four of them each frame
	private static final FormattedCharSequence[] GLYPHS = IntStream.range(0, Address.LETTERS)
		.mapToObj(letter -> Address.glyph(letter)
			.getVisualOrderText())
		.toArray(FormattedCharSequence[]::new);

	public static class RenderState extends BlockEntityRenderState {
		@Nullable
		Address address;
	}

	public StarstoneRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public RenderState createRenderState() {
		return new RenderState();
	}

	@Override
	public void extractRenderState(StarstoneBlockEntity blockEntity, RenderState state, float partialTicks, Vec3 cameraPos,
		ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPos, breakProgress);
		state.address = blockEntity.getAddress();
	}

	@Override
	public void submit(RenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.address != null)
			submitGlyphs(state.address, poseStack, collector);
	}

	/**
	 * Draws the glyphs in the space of the lower block (the item model uses the same).
	 */
	public static void submitGlyphs(Address address, PoseStack poseStack, SubmitNodeCollector collector) {
		Font font = Minecraft.getInstance().font;
		for (int i = 0; i < SIDES.length; i++) {
			FormattedCharSequence glyph = GLYPHS[address.letter(i)];
			poseStack.pushPose();
			poseStack.translate(.5f, GLYPH_Y, .5f);
			poseStack.rotateDegrees(Axis.YP, -SIDES[i].toYRot());
			poseStack.translate(0, 0, FACE_OFFSET);
			poseStack.scale(GLYPH_SCALE, -GLYPH_SCALE, GLYPH_SCALE);
			// The width includes a pixel of spacing after the letter, and letters are 7 pixels tall
			collector.submitText(poseStack, -(font.width(glyph) - 1) / 2f, -3.5f, glyph, false, Font.DisplayMode.POLYGON_OFFSET,
				LightCoordsUtil.FULL_BRIGHT, 0xFF000000 | Address.GLYPH_COLOR, 0, 0);
			poseStack.popPose();
		}
	}

	// The glyphs are on the upper half, outside the block entity's own block
	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

}

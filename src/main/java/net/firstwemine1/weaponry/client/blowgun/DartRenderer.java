package net.firstwemine1.weaponry.client.blowgun;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.firstwemine1.weaponry.blowgun.Blowgun;
import net.firstwemine1.weaponry.blowgun.Dart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** A dart in flight or stuck in a block: its own item sprite, tip first along its path. */
public class DartRenderer extends EntityRenderer<Dart, DartRenderer.State> {
	/** Dart sprites point up and to the right, like vanilla items; turn that onto +X. */
	private static final float TEXTURE_TILT = -45.0f;
	private static final float SCALE = 0.6f;

	private final ItemModelResolver itemModelResolver;

	public DartRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemModelResolver = context.getItemModelResolver();
	}

	public static class State extends EntityRenderState {
		public final ItemStackRenderState item = new ItemStackRenderState();
		public float yRot;
		public float xRot;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Dart dart, State state, float partialTick) {
		super.extractRenderState(dart, state, partialTick);
		itemModelResolver.updateForNonLiving(state.item, new ItemStack(Blowgun.dart(dart.dartType())), ItemDisplayContext.NONE, dart);
		state.yRot = dart.getYRot(partialTick);
		state.xRot = dart.getXRot(partialTick);
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		poseStack.mulPose(Axis.YP.rotationDegrees(state.yRot - 90.0f));
		poseStack.mulPose(Axis.ZP.rotationDegrees(state.xRot));
		poseStack.mulPose(Axis.ZP.rotationDegrees(TEXTURE_TILT));
		poseStack.scale(SCALE, SCALE, SCALE);
		state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		poseStack.popPose();
		super.submit(state, poseStack, collector, camera);
	}
}

package net.firstwemine1.weaponry.client.blowgun;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.util.math.vector.Vector3f;
import net.firstwemine1.weaponry.blowgun.Blowgun;
import net.firstwemine1.weaponry.blowgun.Dart;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.inventory.container.PlayerContainer;
import net.minecraft.client.renderer.model.ItemCameraTransforms;
import net.minecraft.item.ItemStack;

/** A dart in flight or stuck in a block: its own item sprite, tip first along its path. */
public class DartRenderer extends EntityRenderer<Dart> {
	/** Dart sprites point up and to the right, like vanilla items; turn that onto +X. */
	private static final float TEXTURE_TILT = -45.0f;
	private static final float SCALE = 0.6f;

	private final ItemRenderer itemRenderer;

	public DartRenderer(net.minecraft.client.renderer.entity.EntityRendererManager dispatcher, ItemRenderer itemRenderer) {
		super(dispatcher);
		this.itemRenderer = itemRenderer;
	}

	@Override
	public void render(Dart dart, float yaw, float partialTick, MatrixStack poseStack, IRenderTypeBuffer buffers, int light) {
		ItemStack stack = new ItemStack(Blowgun.dart(dart.dartType()));
		poseStack.pushPose();
		poseStack.mulPose(Vector3f.YP.rotationDegrees(MathHelper.lerp(partialTick, dart.yRotO, dart.yRot) - 90.0f));
		poseStack.mulPose(Vector3f.ZP.rotationDegrees(MathHelper.lerp(partialTick, dart.xRotO, dart.xRot)));
		poseStack.mulPose(Vector3f.ZP.rotationDegrees(TEXTURE_TILT));
		poseStack.scale(SCALE, SCALE, SCALE);
		itemRenderer.renderStatic(stack, ItemCameraTransforms.TransformType.NONE, light, OverlayTexture.NO_OVERLAY, poseStack, buffers);
		poseStack.popPose();
		super.render(dart, yaw, partialTick, poseStack, buffers, light);
	}

	@Override
	public ResourceLocation getTextureLocation(Dart dart) {
		return PlayerContainer.BLOCK_ATLAS;
	}
}

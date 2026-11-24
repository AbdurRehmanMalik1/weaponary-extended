package net.firstwemine1.weaponry.client.blowgun;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.firstwemine1.weaponry.blowgun.Blowgun;
import net.firstwemine1.weaponry.blowgun.Dart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.world.item.ItemStack;

/** A dart in flight or stuck in a block: its own item sprite, tip first along its path. */
public class DartRenderer extends EntityRenderer<Dart> {
	/** Dart sprites point up and to the right, like vanilla items; turn that onto +X. */
	private static final float TEXTURE_TILT = -45.0f;
	private static final float SCALE = 0.6f;

	private final ItemRenderer itemRenderer;

	public DartRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemRenderer = context.getItemRenderer();
	}

	@Override
	public void render(Dart dart, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
		ItemStack stack = new ItemStack(Blowgun.dart(dart.dartType()));
		poseStack.pushPose();
		poseStack.mulPose(Vector3f.YP.rotationDegrees(Mth.lerp(partialTick, dart.yRotO, dart.getYRot()) - 90.0f));
		poseStack.mulPose(Vector3f.ZP.rotationDegrees(Mth.lerp(partialTick, dart.xRotO, dart.getXRot())));
		poseStack.mulPose(Vector3f.ZP.rotationDegrees(TEXTURE_TILT));
		poseStack.scale(SCALE, SCALE, SCALE);
		itemRenderer.renderStatic(stack, ItemTransforms.TransformType.NONE, light, OverlayTexture.NO_OVERLAY, poseStack, buffers, dart.getId());
		poseStack.popPose();
		super.render(dart, yaw, partialTick, poseStack, buffers, light);
	}

	@Override
	public ResourceLocation getTextureLocation(Dart dart) {
		return InventoryMenu.BLOCK_ATLAS;
	}
}

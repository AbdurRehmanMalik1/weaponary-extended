package net.firstwemine1.weaponry.client.blowgun;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Matrix3f;
import com.mojang.math.Quaternion;
import com.mojang.math.Vector3f;
import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.blowgun.Blowgun;
import net.firstwemine1.weaponry.blowgun.BlowgunItem;
import com.mojang.blaze3d.platform.InputConstants;
import net.firstwemine1.weaponry.blowgun.SelectDartPayload;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * The raised blowgun on the client. Third person: the tube is fixed to the head, from the lips out along the view,
 * and both arms reach for it ({@link #pose}). First person: the same tube runs from just under the view out to
 * the crosshair. The dart in flight is drawn by {@link DartRenderer}.
 */
public final class BlowgunClient {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(Weaponry.id("blowgun"), "main");
	public static final ResourceLocation TEXTURE = Weaponry.id("textures/entity/blowgun.png");
	/** Where the hands hold the tube, pixels out from the lips: the right hand near the mouth, the left further out. */
	private static final float RIGHT_GRIP = 4.0f;
	private static final float LEFT_GRIP = 12.0f;
	/** First person: how far below the view the tube runs, and how far forward it starts, blocks. */
	private static final float FIRST_PERSON_DROP = 0.2f;
	private static final float FIRST_PERSON_FORWARD = 0.18f;
	private static ModelPart tube;
	/** Loads the next dart type while holding the blowgun. Default R; rebindable under Controls. */
	public static final KeyMapping NEXT_DART = new KeyMapping("key.weaponry.next_dart", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R,
			"key.categories.weaponry");

	private BlowgunClient() {
	}

	public static void register(IEventBus modBus) {
		modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> event.registerLayerDefinition(LAYER, BlowgunModel::createLayer));
		modBus.addListener((net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) -> net.minecraftforge.client.ClientRegistry.registerKeyBinding(NEXT_DART));
		MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
			if (event.phase != TickEvent.Phase.END) {
				return;
			}
			Minecraft client = Minecraft.getInstance();
			while (NEXT_DART.consumeClick()) {
				if (client.player != null && !Blowgun.heldBlowgun(client.player).isEmpty()) {
					selectDart(1);
				}
			}
		});
		modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerEntityRenderer(Blowgun.DART, DartRenderer::new));
		modBus.addListener((EntityRenderersEvent.AddLayers event) -> {
			for (String skin : event.getSkins()) {
				if (event.getSkin(skin) instanceof PlayerRenderer player) {
					player.addLayer(new BlowgunLayer(player));
				}
			}
		});
		// First person: the raised blowgun is a tube from under the view out to the crosshair, not an item in the hand.
		MinecraftForge.EVENT_BUS.addListener((RenderHandEvent event) -> {
			var player = Minecraft.getInstance().player;
			if (player != null && raised(player) && player.getUsedItemHand() == event.getHand()) {
				renderFirstPerson(event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight());
				event.setCanceled(true);
			}
		});
	}

	/** Asks the server to load the next (+1) or previous (-1) dart type. */
	public static void selectDart(int step) {
		if (Minecraft.getInstance().getConnection() != null) {
			SelectDartPayload.CHANNEL.sendToServer(new SelectDartPayload(step));
		}
	}

	/** A mouse wheel notch while the blowgun is raised loads the next (wheel down) or previous dart. Returns whether it was used. */
	public static boolean scroll(double amount) {
		var player = Minecraft.getInstance().player;
		if (player == null || amount == 0 || !raised(player)) {
			return false;
		}
		selectDart(amount < 0 ? 1 : -1);
		return true;
	}

	/** Whether this entity has the blowgun at its lips (holding use with it). */
	public static boolean raised(LivingEntity entity) {
		return entity.isUsingItem() && entity.getUseItem().getItem() instanceof BlowgunItem;
	}

	/** Whether {@code stack} is the blowgun this entity has raised. */
	public static boolean raisedStack(LivingEntity entity, ItemStack stack) {
		return raised(entity) && entity.getItemInHand(entity.getUsedItemHand()) == stack;
	}

	static ModelPart tube() {
		if (tube == null) {
			tube = Minecraft.getInstance().getEntityModels().bakeLayer(LAYER).getChild("tube");
		}
		return tube;
	}

	/** Third person: both arms reach for the tube, wherever the head points it. Runs after vanilla's setup. */
	public static void pose(HumanoidModel<?> model, LivingEntity entity) {
		if (!raised(entity)) {
			return;
		}
		// The head's rotation, in the order ModelPart applies it (Z, then Y, then X).
		Quaternion rotation = Vector3f.ZP.rotation(model.head.zRot);
		rotation.mul(Vector3f.YP.rotation(model.head.yRot));
		rotation.mul(Vector3f.XP.rotation(model.head.xRot));
		Matrix3f head = new Matrix3f(rotation);
		Vector3f mouth = new Vector3f(0, BlowgunModel.MOUTH_Y, BlowgunModel.MOUTH_Z);
		mouth.transform(head);
		mouth.add(model.head.x, model.head.y, model.head.z);
		Vector3f forward = new Vector3f(0, 0, -1);
		forward.transform(head);
		aim(model.rightArm, along(forward, RIGHT_GRIP, mouth));
		aim(model.leftArm, along(forward, LEFT_GRIP, mouth));
	}

	/** {@code from} plus {@code distance} along {@code direction}. */
	private static Vector3f along(Vector3f direction, float distance, Vector3f from) {
		Vector3f point = direction.copy();
		point.mul(distance);
		point.add(from);
		return point;
	}

	/** Swings an arm (which hangs along +Y from its shoulder) so its hand points at {@code target}. */
	private static void aim(ModelPart arm, Vector3f target) {
		Vector3f d = target.copy();
		d.sub(new Vector3f(arm.x, arm.y, arm.z));
		d.normalize();
		float x = -(float) Math.acos(Math.max(-1, Math.min(1, d.y())));
		float s = (float) Math.sin(x);
		arm.xRot = x;
		arm.yRot = Math.abs(s) < 1e-4f ? 0 : (float) Math.atan2(d.x() / s, d.z() / s);
		arm.zRot = 0;
	}

	/** Draws the tube in the head's space (the pose stack already turned with the head). */
	static void renderTube(PoseStack poseStack, MultiBufferSource buffers, int light) {
		tube().render(poseStack, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, OverlayTexture.NO_OVERLAY);
	}

	/** First person: the tube from just under the view out toward the crosshair. */
	public static void renderFirstPerson(PoseStack poseStack, MultiBufferSource buffers, int light) {
		poseStack.pushPose();
		poseStack.translate(0, -FIRST_PERSON_DROP, -FIRST_PERSON_FORWARD);
		// Model space has Y down and X mirrored, as when a model is drawn on an entity.
		poseStack.scale(-1, -1, 1);
		poseStack.translate(0, -BlowgunModel.MOUTH_Y / 16.0f, 0);
		renderTube(poseStack, buffers, light);
		poseStack.popPose();
	}
}

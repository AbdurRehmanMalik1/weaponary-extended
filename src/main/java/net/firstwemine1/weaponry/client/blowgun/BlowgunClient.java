package net.firstwemine1.weaponry.client.blowgun;

import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.blowgun.Blowgun;
import net.firstwemine1.weaponry.blowgun.BlowgunItem;
import com.mojang.blaze3d.platform.InputConstants;
import net.firstwemine1.weaponry.blowgun.SelectDartPayload;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * The raised blowgun on the client. Third person: the tube is fixed to the head, from the lips out along the view,
 * and both arms reach for it ({@link #pose}). First person: the same tube runs from just under the view out to
 * the crosshair. The dart in flight is drawn by {@link DartRenderer}.
 */
public final class BlowgunClient {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(Weaponry.id("blowgun"), "main");
	public static final Identifier TEXTURE = Weaponry.id("textures/entity/blowgun.png");
	/** Where the hands hold the tube, pixels out from the lips: the right hand near the mouth, the left further out. */
	private static final float RIGHT_GRIP = 4.0f;
	private static final float LEFT_GRIP = 12.0f;
	/** First person: how far below the view the tube runs, and how far forward it starts, blocks. */
	private static final float FIRST_PERSON_DROP = 0.2f;
	private static final float FIRST_PERSON_FORWARD = 0.18f;
	private static ModelPart tube;
	/** Loads the next dart type while holding the blowgun. Default R; rebindable under Controls. */
	public static final KeyMapping.Category KEYS = KeyMapping.Category.register(Weaponry.id("weaponry"));
	public static final KeyMapping NEXT_DART = new KeyMapping("key.weaponry.next_dart", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, KEYS);

	private BlowgunClient() {
	}

	public static void register(IEventBus modBus) {
		modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> event.registerLayerDefinition(LAYER, BlowgunModel::createLayer));
		modBus.addListener((RegisterKeyMappingsEvent event) -> event.register(NEXT_DART));
		NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> {
			Minecraft client = Minecraft.getInstance();
			while (NEXT_DART.consumeClick()) {
				if (client.player != null && !Blowgun.heldBlowgun(client.player).isEmpty()) {
					selectDart(1);
				}
			}
		});
		modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerEntityRenderer(Blowgun.DART, DartRenderer::new));
		modBus.addListener((EntityRenderersEvent.AddLayers event) -> {
			for (var skin : event.getSkins()) {
				net.minecraft.client.renderer.entity.player.AvatarRenderer<?> player = event.getPlayerRenderer(skin);
				if (player != null) {
					player.addLayer(new BlowgunLayer(player));
				}
			}
		});
	}

	/** Asks the server to load the next (+1) or previous (-1) dart type. */
	public static void selectDart(int step) {
		if (Minecraft.getInstance().getConnection() != null && Minecraft.getInstance().getConnection().hasChannel(SelectDartPayload.TYPE)) {
			ClientPacketDistributor.sendToServer(new SelectDartPayload(step));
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
		Matrix3f head = new Matrix3f().rotationZYX(model.head.zRot, model.head.yRot, model.head.xRot);
		Vector3f pivot = new Vector3f(model.head.x, model.head.y, model.head.z);
		Vector3f mouth = head.transform(new Vector3f(0, BlowgunModel.MOUTH_Y, BlowgunModel.MOUTH_Z)).add(pivot);
		Vector3f forward = head.transform(new Vector3f(0, 0, -1));
		aim(model.rightArm, new Vector3f(forward).mul(RIGHT_GRIP).add(mouth));
		aim(model.leftArm, new Vector3f(forward).mul(LEFT_GRIP).add(mouth));
	}

	/** Swings an arm (which hangs along +Y from its shoulder) so its hand points at {@code target}. */
	private static void aim(ModelPart arm, Vector3f target) {
		Vector3f d = target.sub(arm.x, arm.y, arm.z).normalize();
		float x = -(float) Math.acos(Math.max(-1, Math.min(1, d.y)));
		float s = (float) Math.sin(x);
		arm.xRot = x;
		arm.yRot = Math.abs(s) < 1e-4f ? 0 : (float) Math.atan2(d.x / s, d.z / s);
		arm.zRot = 0;
	}

	/** Draws the tube in the head's space (the pose stack already turned with the head). */
	static void renderTube(PoseStack poseStack, SubmitNodeCollector collector, int light) {
		collector.submitModelPart(tube(), poseStack, RenderTypes.entityCutoutNoCull(TEXTURE), light, OverlayTexture.NO_OVERLAY, null);
	}

	/** First person: the tube from just under the view out toward the crosshair. */
	public static void renderFirstPerson(PoseStack poseStack, SubmitNodeCollector collector, int light) {
		poseStack.pushPose();
		poseStack.translate(0, -FIRST_PERSON_DROP, -FIRST_PERSON_FORWARD);
		// Model space has Y down and X mirrored, as when a model is drawn on an entity.
		poseStack.scale(-1, -1, 1);
		poseStack.translate(0, -BlowgunModel.MOUTH_Y / 16.0f, 0);
		renderTube(poseStack, collector, light);
		poseStack.popPose();
	}
}

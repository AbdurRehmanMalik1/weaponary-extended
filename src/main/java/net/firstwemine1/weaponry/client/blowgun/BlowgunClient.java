package net.firstwemine1.weaponry.client.blowgun;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.util.math.vector.Matrix3f;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3f;
import net.firstwemine1.weaponry.Weaponry;
import net.firstwemine1.weaponry.blowgun.Blowgun;
import net.firstwemine1.weaponry.blowgun.BlowgunItem;
import net.minecraft.client.util.InputMappings;
import net.firstwemine1.weaponry.blowgun.SelectDartPayload;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.glfw.GLFW;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.model.BipedModel;
import net.minecraft.client.renderer.model.ModelRenderer;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ResourceLocation;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;

/**
 * The raised blowgun on the client. Third person: the tube is fixed to the head, from the lips out along the view,
 * and both arms reach for it ({@link #pose}). First person: the same tube runs from just under the view out to
 * the crosshair. The dart in flight is drawn by {@link DartRenderer}.
 */
public final class BlowgunClient {
	public static final ResourceLocation TEXTURE = Weaponry.id("textures/entity/blowgun.png");
	/** Where the hands hold the tube, pixels out from the lips: the right hand near the mouth, the left further out. */
	private static final float RIGHT_GRIP = 4.0f;
	private static final float LEFT_GRIP = 12.0f;
	/** First person: how far below the view the tube runs, and how far forward it starts, blocks. */
	private static final float FIRST_PERSON_DROP = 0.2f;
	private static final float FIRST_PERSON_FORWARD = 0.18f;
	private static ModelRenderer tube;
	/** Loads the next dart type while holding the blowgun. Default R; rebindable under Controls. */
	public static final KeyBinding NEXT_DART = new KeyBinding("key.weaponry.next_dart", InputMappings.Type.KEYSYM, GLFW.GLFW_KEY_R,
			"key.categories.weaponry");

	private BlowgunClient() {
	}

	public static void register(IEventBus modBus) {
		modBus.addListener((FMLClientSetupEvent event) -> {
			ClientRegistry.registerKeyBinding(NEXT_DART);
			RenderingRegistry.registerEntityRenderingHandler(Blowgun.DART,
					manager -> new DartRenderer(manager, Minecraft.getInstance().getItemRenderer()));
			// 1.16.5 has no layer event: the tube goes straight onto both player renderers.
			event.enqueueWork(() -> {
				for (PlayerRenderer player : Minecraft.getInstance().getEntityRenderDispatcher().getSkinMap().values()) {
					player.addLayer(new BlowgunLayer(player));
				}
			});
		});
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
		// First person: the raised blowgun is a tube from under the view out to the crosshair, not an item in the hand.
		MinecraftForge.EVENT_BUS.addListener((RenderHandEvent event) -> {
			net.minecraft.client.entity.player.ClientPlayerEntity player = Minecraft.getInstance().player;
			if (player != null && raised(player) && player.getUsedItemHand() == event.getHand()) {
				renderFirstPerson(event.getMatrixStack(), event.getBuffers(), event.getLight());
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
		net.minecraft.client.entity.player.ClientPlayerEntity player = Minecraft.getInstance().player;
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

	static ModelRenderer tube() {
		if (tube == null) {
			tube = BlowgunModel.createTube();
		}
		return tube;
	}

	/** Third person: both arms reach for the tube, wherever the head points it. Runs after vanilla's setup. */
	public static void pose(BipedModel<?> model, LivingEntity entity) {
		if (!raised(entity)) {
			return;
		}
		// The head's rotation, in the order ModelRenderer applies it (Z, then Y, then X).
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
	private static void aim(ModelRenderer arm, Vector3f target) {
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
	static void renderTube(MatrixStack poseStack, IRenderTypeBuffer buffers, int light) {
		tube().render(poseStack, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, OverlayTexture.NO_OVERLAY);
	}

	/** First person: the tube from just under the view out toward the crosshair. */
	public static void renderFirstPerson(MatrixStack poseStack, IRenderTypeBuffer buffers, int light) {
		poseStack.pushPose();
		poseStack.translate(0, -FIRST_PERSON_DROP, -FIRST_PERSON_FORWARD);
		// Model space has Y down and X mirrored, as when a model is drawn on an entity.
		poseStack.scale(-1, -1, 1);
		poseStack.translate(0, -BlowgunModel.MOUTH_Y / 16.0f, 0);
		renderTube(poseStack, buffers, light);
		poseStack.popPose();
	}
}

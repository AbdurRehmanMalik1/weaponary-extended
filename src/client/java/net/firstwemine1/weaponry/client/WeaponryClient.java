package net.firstwemine1.weaponry.client;

import net.minecraft.world.item.Items;
import net.minecraft.world.item.CrossbowItem;
import net.firstwemine1.weaponry.crossbow.RapidCrossbowItem;
import net.firstwemine1.weaponry.crossbow.ModCrossbows;
import net.firstwemine1.weaponry.crossbow.Magazine;
import net.firstwemine1.weaponry.client.crossbow.RapidCrossbowClient;
import net.firstwemine1.weaponry.ability.WarPickAbility;
import net.firstwemine1.weaponry.ability.FlailAbility;
import net.firstwemine1.weaponry.bow.BowState;
import net.firstwemine1.weaponry.bow.ModBows;
import net.firstwemine1.weaponry.bow.WeaponBowItem;
import net.firstwemine1.weaponry.client.blowgun.BlowgunClient;
import net.firstwemine1.weaponry.client.parasol.ParasolClient;
import net.firstwemine1.weaponry.client.render.RopeDartRenderer;
import net.firstwemine1.weaponry.client.render.ThrownWeaponRenderer;
import net.firstwemine1.weaponry.effect.ModEffects;
import net.firstwemine1.weaponry.entity.ModEntities;
import net.firstwemine1.weaponry.item.ModItems;
import net.firstwemine1.weaponry.item.WeaponItem;
import net.firstwemine1.weaponry.item.WeaponType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.model.ModelLoadingRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.object.builder.v1.client.model.FabricModelPredicateProviderRegistry;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.firstwemine1.weaponry.caltrops.Caltrops;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;

/**
 * Client-only setup: renderers for ability entities, the flipped war pick model, the flail's wind-up
 * frames, the bows' draw animation, wrapped tooltips, and the Stagger and Daze screen wobble.
 */
public class WeaponryClient implements ClientModInitializer {
	/**
	 * Both effects use the nausea-style view wobble (vanilla Nausea winds it up to 1.0). Stagger is a
	 * short, sharp lurch: it winds up fast. Daze is a slower, steadier sway.
	 */
	private static final float STAGGER_WOBBLE = 0.6f;
	private static final float STAGGER_WOBBLE_PER_TICK = 0.15f;
	private static final float DAZE_WOBBLE = 0.5f;
	private static final float DAZE_WOBBLE_PER_TICK = 0.04f;

	@Override
	public void onInitializeClient() {
		EntityRendererRegistry.register(ModEntities.THROWN_WEAPON, ThrownWeaponRenderer::new);
		EntityRendererRegistry.register(ModEntities.ROPE_DART, RopeDartRenderer::new);
		EntityRendererRegistry.register(Caltrops.THROWN, ThrownItemRenderer::new);
		BlockRenderLayerMap.INSTANCE.putBlock(Caltrops.BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutout(), net.firstwemine1.weaponry.pavise.Pavise.BLOCK,
				net.firstwemine1.weaponry.barricade.Barricade.BLOCK, net.firstwemine1.weaponry.chevaldefrise.ChevalDeFrise.BLOCK);
		for (WeaponItem item : ModItems.variants(WeaponType.WAR_PICK)) {
			FabricModelPredicateProviderRegistry.register(item, WarPickAbility.FLIPPED_ID,
					(stack, level, entity, seed) -> WarPickAbility.isFlipped(stack) ? 1 : 0);
		}
		for (WeaponItem item : ModItems.variants(WeaponType.FLAIL)) {
			FabricModelPredicateProviderRegistry.register(item, FlailAbility.SPIN_ID,
					(stack, level, entity, seed) -> FlailAbility.spinFrame(stack, entity));
		}
		ModelLoadingRegistry.INSTANCE.registerModelProvider((manager, out) -> out.accept(RopeDartRenderer.HEAD_MODEL));
		ModBows.all().forEach(WeaponryClient::registerBowAnimation);
		ParasolClient.register();
		BlowgunClient.register();
		registerHeavyCrossbowAnimation();
		registerRapidCrossbowAnimation();
		ClientTickEvents.END_CLIENT_TICK.register(RapidCrossbowClient::tick);
		TooltipLines.register();
		ClientTickEvents.END_CLIENT_TICK.register(client -> wobble(client.player));
	}

	/**
	 * The properties vanilla gives {@code minecraft:crossbow}. {@code getChargeDuration} already gives
	 * this crossbow's own load time, so the frames switch at the right moments.
	 */
	private static void registerHeavyCrossbowAnimation() {
		FabricModelPredicateProviderRegistry.register(ModCrossbows.HEAVY, new ResourceLocation("pull"), (stack, level, entity, seed) ->
				entity == null || CrossbowItem.isCharged(stack) ? 0.0f
						: (stack.getUseDuration() - entity.getUseItemRemainingTicks()) / (float) CrossbowItem.getChargeDuration(stack));
		FabricModelPredicateProviderRegistry.register(ModCrossbows.HEAVY, new ResourceLocation("pulling"), (stack, level, entity, seed) ->
				entity != null && entity.isUsingItem() && entity.getUseItem() == stack && !CrossbowItem.isCharged(stack) ? 1.0f : 0.0f);
		FabricModelPredicateProviderRegistry.register(ModCrossbows.HEAVY, new ResourceLocation("charged"), (stack, level, entity, seed) ->
				CrossbowItem.isCharged(stack) ? 1.0f : 0.0f);
		FabricModelPredicateProviderRegistry.register(ModCrossbows.HEAVY, new ResourceLocation("firework"), (stack, level, entity, seed) ->
				CrossbowItem.containsChargedProjectile(stack, Items.FIREWORK_ROCKET) ? 1.0f : 0.0f);
	}

	/** While reloading, {@code pull} shows how full the magazine is, so the string draws back as it fills. */
	private static void registerRapidCrossbowAnimation() {
		FabricModelPredicateProviderRegistry.register(ModCrossbows.RAPID, new ResourceLocation("pull"), (stack, level, entity, seed) ->
				RapidCrossbowItem.magazine(stack).count() / (float) Magazine.CAPACITY);
		FabricModelPredicateProviderRegistry.register(ModCrossbows.RAPID, new ResourceLocation("pulling"), (stack, level, entity, seed) ->
				entity != null && entity.isUsingItem() && entity.getUseItem().is(ModCrossbows.RAPID) ? 1.0f : 0.0f);
		FabricModelPredicateProviderRegistry.register(ModCrossbows.RAPID, new ResourceLocation("charged"), (stack, level, entity, seed) ->
				RapidCrossbowItem.looksLoaded(stack, entity) ? 1.0f : 0.0f);
	}

	/**
	 * The {@code pull} and {@code pulling} properties vanilla gives {@code minecraft:bow}, which pick the
	 * draw frame. {@code pull} is measured against this bow's own draw time (and any Quick Nock head
	 * start), so every bow reaches its last frame when it's fully drawn.
	 */
	private static void registerBowAnimation(WeaponBowItem bow) {
		FabricModelPredicateProviderRegistry.register(bow, new ResourceLocation("pull"), (stack, level, entity, seed) ->
				entity == null || entity.getUseItem() != stack ? 0.0f
						: (entity.getTicksUsingItem() + BowState.headStart(entity)) / (float) bow.drawTicks(entity));
		FabricModelPredicateProviderRegistry.register(bow, new ResourceLocation("pulling"), (stack, level, entity, seed) ->
				entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1.0f : 0.0f);
	}

	/**
	 * Vanilla only wobbles the view for Nausea with over 3 s left, so these short effects would never
	 * show. After the player's tick, wind the wobble up while affected; vanilla winds it back down.
	 */
	private static void wobble(LocalPlayer player) {
		if (player == null) {
			return;
		}
		if (player.hasEffect(ModEffects.STAGGER)) {
			windUp(player, STAGGER_WOBBLE, STAGGER_WOBBLE_PER_TICK);
		} else if (player.hasEffect(ModEffects.DAZE)) {
			windUp(player, DAZE_WOBBLE, DAZE_WOBBLE_PER_TICK);
		}
	}

	private static void windUp(LocalPlayer player, float max, float perTick) {
		// The nausea wobble is still called portalTime in this version.
		player.portalTime = Math.max(player.portalTime, Math.min(max, player.oPortalTime + perTick));
	}
}

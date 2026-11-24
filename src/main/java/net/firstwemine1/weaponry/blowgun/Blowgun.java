package net.firstwemine1.weaponry.blowgun;

import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;

import net.firstwemine1.weaponry.Weaponry;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;

/** The blowgun, its six darts, and the flying dart. */
public final class Blowgun {
	public static final BlowgunItem ITEM = new BlowgunItem(new Item.Properties().tab(net.firstwemine1.weaponry.item.ModItems.tab()));
	/** The puff of a shot: one of 11 recordings, picked at random (sounds.json item.blowgun.shoot). */
	public static final net.minecraft.sounds.SoundEvent SHOOT_SOUND =
			new net.minecraft.sounds.SoundEvent(Weaponry.id("item.blowgun.shoot"));
	private static final Map<DartType, DartItem> DARTS = new EnumMap<>(DartType.class);
	public static final EntityType<Dart> DART = EntityType.Builder.<Dart>of(Dart::new, MobCategory.MISC)
			.sized(0.25f, 0.25f)
			.clientTrackingRange(4)
			.updateInterval(20)
			.build("dart");
	/** Blinding: a mob can only find a target this close, blocks. */
	public static final double BLIND_RANGE = 3.0;
	private static final java.util.UUID BLIND_ID = java.util.UUID.nameUUIDFromBytes("weaponry:blinding_dart".getBytes(java.nio.charset.StandardCharsets.UTF_8));
	/** Blinded mobs, and the game time their blindness wears off. */
	private static final Map<Mob, Long> BLINDED = new WeakHashMap<>();

	static {
		for (DartType type : DartType.values()) {
			DARTS.put(type, new DartItem(type, new Item.Properties().tab(net.firstwemine1.weaponry.item.ModItems.tab()).stacksTo(16)));
		}
	}

	private Blowgun() {
	}

	public static void register() {
		Registry.register(Registry.ITEM, Weaponry.id(BlowgunItem.ID), ITEM);
		Registry.register(Registry.SOUND_EVENT, SHOOT_SOUND.getLocation(), SHOOT_SOUND);
		for (DartType type : DartType.values()) {
			Registry.register(Registry.ITEM, Weaponry.id(type.id()), DARTS.get(type));
		}
		Registry.register(Registry.ENTITY_TYPE, Weaponry.id("dart"), DART);
		ServerPlayNetworking.registerGlobalReceiver(SelectDartPayload.ID, (server, player, handler, buf, responseSender) -> {
			SelectDartPayload payload = SelectDartPayload.read(buf);
			server.execute(() -> {
				ItemStack blowgun = heldBlowgun(player);
				if (!blowgun.isEmpty()) {
					BlowgunItem.cycle(player, blowgun, payload.step());
				}
			});
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> BLINDED.entrySet().removeIf(entry -> {
			Mob mob = entry.getKey();
			if (mob.isRemoved() || mob.level.getGameTime() >= entry.getValue()) {
				AttributeInstance range = mob.getAttribute(Attributes.FOLLOW_RANGE);
				if (range != null) {
					range.removeModifier(BLIND_ID);
				}
				return true;
			}
			return false;
		}));
	}

	/** The blowgun in the player's main hand, else the off hand, else {@link ItemStack#EMPTY}. */
	public static ItemStack heldBlowgun(net.minecraft.world.entity.player.Player player) {
		for (InteractionHand hand : InteractionHand.values()) {
			if (player.getItemInHand(hand).getItem() instanceof BlowgunItem) {
				return player.getItemInHand(hand);
			}
		}
		return ItemStack.EMPTY;
	}

	public static DartItem dart(DartType type) {
		return DARTS.get(type);
	}

	/** Blinding dart on a mob: it drops its target, and for 4 s can only pick one within {@link #BLIND_RANGE}. */
	static void blindMob(Mob mob) {
		mob.setTarget(null);
		AttributeInstance range = mob.getAttribute(Attributes.FOLLOW_RANGE);
		if (range != null) {
			range.removeModifier(BLIND_ID);
			double cut = Math.min(0, BLIND_RANGE - range.getValue());
			range.addTransientModifier(new AttributeModifier(BLIND_ID, "weaponry:blinding_dart", cut, AttributeModifier.Operation.ADDITION));
		}
		BLINDED.put(mob, mob.level.getGameTime() + DartType.BLIND_TICKS);
	}
}

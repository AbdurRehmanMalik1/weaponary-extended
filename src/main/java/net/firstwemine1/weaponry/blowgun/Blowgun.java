package net.firstwemine1.weaponry.blowgun;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;

import net.firstwemine1.weaponry.Weaponry;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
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
	// Made during registration (RegisterEvent): items and entity types can only be created while the registries are open.
	public static BlowgunItem ITEM;
	/** The puff of a shot: one of 11 recordings, picked at random (sounds.json item.blowgun.shoot). */
	public static final net.minecraft.sounds.SoundEvent SHOOT_SOUND =
			net.minecraft.sounds.SoundEvent.createVariableRangeEvent(Weaponry.id("item.blowgun.shoot"));
	private static final Map<DartType, DartItem> DARTS = new EnumMap<>(DartType.class);
	public static EntityType<Dart> DART;
	/** Blinding: a mob can only find a target this close, blocks. */
	public static final double BLIND_RANGE = 3.0;
	private static final ResourceLocation BLIND_ID = Weaponry.id("blinding_dart");
	/** Blinded mobs, and the game time their blindness wears off. */
	private static final Map<Mob, Long> BLINDED = new WeakHashMap<>();

	private Blowgun() {
	}

	public static void register(IEventBus modBus) {
		modBus.addListener((RegisterEvent event) -> {
			event.register(Registries.SOUND_EVENT, helper -> helper.register(SHOOT_SOUND.location(), SHOOT_SOUND));
			event.register(Registries.ENTITY_TYPE, helper -> {
				DART = EntityType.Builder.<Dart>of(Dart::new, MobCategory.MISC)
						.sized(0.25f, 0.25f)
						.eyeHeight(0.1f)
						.clientTrackingRange(4)
						.updateInterval(20)
						.build(ResourceKey.create(Registries.ENTITY_TYPE, Weaponry.id("dart")));
				helper.register(Weaponry.id("dart"), DART);
			});
			event.register(Registries.ITEM, helper -> {
				ITEM = new BlowgunItem(new Item.Properties()
						.setId(ResourceKey.create(Registries.ITEM, Weaponry.id(BlowgunItem.ID))));
				helper.register(Weaponry.id(BlowgunItem.ID), ITEM);
				for (DartType type : DartType.values()) {
					DARTS.put(type, new DartItem(type, new Item.Properties().stacksTo(16)
							.setId(ResourceKey.create(Registries.ITEM, Weaponry.id(type.id())))));
					helper.register(Weaponry.id(type.id()), DARTS.get(type));
				}
			});
		});
		modBus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar("1").playToServer(SelectDartPayload.TYPE, SelectDartPayload.CODEC,
				(payload, context) -> {
					ItemStack blowgun = heldBlowgun(context.player());
					if (!blowgun.isEmpty()) {
						BlowgunItem.cycle(context.player(), blowgun, payload.step());
					}
				}));
		NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post tick) -> BLINDED.entrySet().removeIf(entry -> {
			Mob mob = entry.getKey();
			if (mob.isRemoved() || mob.level().getGameTime() >= entry.getValue()) {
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
			range.addTransientModifier(new AttributeModifier(BLIND_ID, cut, AttributeModifier.Operation.ADD_VALUE));
		}
		BLINDED.put(mob, mob.level().getGameTime() + DartType.BLIND_TICKS);
	}
}

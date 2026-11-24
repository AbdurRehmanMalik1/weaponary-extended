package net.firstwemine1.weaponry.blowgun;

import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;

import net.firstwemine1.weaponry.Weaponry;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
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
	// Made during registration (RegisterEvent): items and entity types can only be created while the registries are open.
	public static BlowgunItem ITEM;
	/** The puff of a shot: one of 11 recordings, picked at random (sounds.json item.blowgun.shoot). */
	public static final net.minecraft.sounds.SoundEvent SHOOT_SOUND =
			new net.minecraft.sounds.SoundEvent(Weaponry.id("item.blowgun.shoot"));
	private static final Map<DartType, DartItem> DARTS = new EnumMap<>(DartType.class);
	public static EntityType<Dart> DART;
	/** Blinding: a mob can only find a target this close, blocks. */
	public static final double BLIND_RANGE = 3.0;
	private static final java.util.UUID BLIND_ID = java.util.UUID.nameUUIDFromBytes("weaponry:blinding_dart".getBytes(java.nio.charset.StandardCharsets.UTF_8));
	/** Blinded mobs, and the game time their blindness wears off. */
	private static final Map<Mob, Long> BLINDED = new WeakHashMap<>();

	private Blowgun() {
	}

	public static void register(IEventBus modBus) {
		modBus.addGenericListener(net.minecraft.sounds.SoundEvent.class, (net.minecraftforge.event.RegistryEvent.Register<net.minecraft.sounds.SoundEvent> event) -> event.getRegistry().register(SHOOT_SOUND.setRegistryName(SHOOT_SOUND.getLocation())));
		modBus.addGenericListener((Class<net.minecraft.world.entity.EntityType<?>>) (Class<?>) net.minecraft.world.entity.EntityType.class, (net.minecraftforge.event.RegistryEvent.Register<net.minecraft.world.entity.EntityType<?>> event) -> {
			DART = EntityType.Builder.<Dart>of(Dart::new, MobCategory.MISC)
					.sized(0.25f, 0.25f)
					.clientTrackingRange(4)
					.updateInterval(20)
					.build("dart");
			event.getRegistry().register(DART.setRegistryName(Weaponry.id("dart")));
		});
		modBus.addGenericListener(net.minecraft.world.item.Item.class, (net.minecraftforge.event.RegistryEvent.Register<net.minecraft.world.item.Item> event) -> {
			ITEM = new BlowgunItem(new Item.Properties().tab(net.firstwemine1.weaponry.item.ModItems.TAB));
			event.getRegistry().register(ITEM.setRegistryName(Weaponry.id(BlowgunItem.ID)));
			for (DartType type : DartType.values()) {
				DARTS.put(type, new DartItem(type, new Item.Properties().tab(net.firstwemine1.weaponry.item.ModItems.TAB).stacksTo(16)));
				event.getRegistry().register(DARTS.get(type).setRegistryName(Weaponry.id(type.id())));
			}
		});
		SelectDartPayload.register((payload, player) -> {
			ItemStack blowgun = heldBlowgun(player);
			if (!blowgun.isEmpty()) {
				BlowgunItem.cycle(player, blowgun, payload.step());
			}
		});
		MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent tick) -> {
			if (tick.phase == TickEvent.Phase.END) {
				endBlindness();
			}
		});
	}

	private static void endBlindness() {
		BLINDED.entrySet().removeIf(entry -> {
			Mob mob = entry.getKey();
			if (mob.isRemoved() || mob.level.getGameTime() >= entry.getValue()) {
				AttributeInstance range = mob.getAttribute(Attributes.FOLLOW_RANGE);
				if (range != null) {
					range.removeModifier(BLIND_ID);
				}
				return true;
			}
			return false;
		});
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

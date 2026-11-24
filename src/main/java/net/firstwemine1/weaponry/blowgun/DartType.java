package net.firstwemine1.weaponry.blowgun;

import net.firstwemine1.weaponry.effect.BleedEffect;
import net.firstwemine1.weaponry.item.WeaponMaterial;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/**
 * The six blowgun darts. The bamboo dart is the plain one (bamboo over string makes 4); the others are 4 bamboo
 * darts and one ingredient, and add their effect on a hit. See pixel-art/weaponry/docs/utility-weapons.md §2.
 */
public enum DartType {
	BAMBOO("bamboo_dart", "Bamboo Dart", null, "2 damage, nothing else"),
	VENOM("venom_dart", "Venom Dart", Items.SPIDER_EYE, "Poison I for 6 s"),
	NUMBING("numbing_dart", "Numbing Dart", Items.PUFFERFISH, "Slowness II for 4 s"),
	BLINDING("blinding_dart", "Blinding Dart", Items.INK_SAC, "Blindness for 4 s; a mob loses its target and can only find one within 3 blocks"),
	EMBER("ember_dart", "Ember Dart", Items.BLAZE_POWDER, "sets the target on fire for 4 s"),
	BARBED("barbed_dart", "Barbed Dart", Items.FLINT, "one stack of Bleed");

	public static final int VENOM_TICKS = 120;
	public static final int NUMBING_TICKS = 80;
	public static final int BLIND_TICKS = 80;
	public static final int EMBER_SECONDS = 4;

	private final String id;
	private final String displayName;
	@Nullable
	private final Item ingredient;
	private final String effect;

	DartType(String id, String displayName, @Nullable Item ingredient, String effect) {
		this.id = id;
		this.displayName = displayName;
		this.ingredient = ingredient;
		this.effect = effect;
	}

	public String id() {
		return id;
	}

	public String displayName() {
		return displayName;
	}

	/** What's added to 4 bamboo darts to make 4 of these; null for the bamboo dart itself. */
	@Nullable
	public Item ingredient() {
		return ingredient;
	}

	/** Tooltip line: what it does on a hit. */
	public String effect() {
		return effect;
	}

	/** The dart's effect on a living target it hit. Server-side. */
	public void apply(LivingEntity target, @Nullable LivingEntity owner) {
		switch (this) {
			case VENOM:
				target.addEffect(new MobEffectInstance(MobEffects.POISON, VENOM_TICKS, 0));
				break;
			case NUMBING:
				target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, NUMBING_TICKS, 1));
				break;
			case BLINDING:
				target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLIND_TICKS, 0));
				if (target instanceof Mob) {
					Blowgun.blindMob((Mob) target);
				}
				break;
			case EMBER:
				target.setSecondsOnFire(EMBER_SECONDS);
				break;
			case BARBED:
				BleedEffect.apply(target, owner, WeaponMaterial.IRON);
				break;
			default:
				break;
		}
	}
}

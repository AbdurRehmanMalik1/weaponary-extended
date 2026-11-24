package net.firstwemine1.weaponry.client.parasol;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;

/**
 * A sound played as is, only quieter: the surrounding rain while you're under your own open parasol. (On Fabric the
 * rain's volume is changed where it's played; on Forge the sound is swapped in PlaySoundEvent, before it's resolved.)
 */
final class QuieterSound implements SoundInstance {
	private final SoundInstance sound;
	private final float factor;

	QuieterSound(SoundInstance sound, float factor) {
		this.sound = sound;
		this.factor = factor;
	}

	@Override
	public ResourceLocation getLocation() {
		return sound.getLocation();
	}

	@Override
	public @Nullable WeighedSoundEvents resolve(SoundManager manager) {
		return sound.resolve(manager);
	}

	@Override
	public net.minecraft.client.resources.sounds.Sound getSound() {
		return sound.getSound();
	}

	@Override
	public SoundSource getSource() {
		return sound.getSource();
	}

	@Override
	public boolean isLooping() {
		return sound.isLooping();
	}

	@Override
	public boolean isRelative() {
		return sound.isRelative();
	}

	@Override
	public int getDelay() {
		return sound.getDelay();
	}

	@Override
	public float getVolume() {
		return sound.getVolume() * factor;
	}

	@Override
	public float getPitch() {
		return sound.getPitch();
	}

	@Override
	public double getX() {
		return sound.getX();
	}

	@Override
	public double getY() {
		return sound.getY();
	}

	@Override
	public double getZ() {
		return sound.getZ();
	}

	@Override
	public Attenuation getAttenuation() {
		return sound.getAttenuation();
	}

	@Override
	public boolean canStartSilent() {
		return sound.canStartSilent();
	}

	@Override
	public boolean canPlaySound() {
		return sound.canPlaySound();
	}
}

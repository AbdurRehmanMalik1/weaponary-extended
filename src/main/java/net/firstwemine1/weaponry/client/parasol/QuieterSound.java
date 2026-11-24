package net.firstwemine1.weaponry.client.parasol;

import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.client.audio.SoundEventAccessor;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import javax.annotation.Nullable;

/**
 * A sound played as is, only quieter: the surrounding rain while you're under your own open parasol. (On Fabric the
 * rain's volume is changed where it's played; on Forge the sound is swapped in PlaySoundEvent, before it's resolved.)
 */
final class QuieterSound implements ISound {
	private final ISound sound;
	private final float factor;

	QuieterSound(ISound sound, float factor) {
		this.sound = sound;
		this.factor = factor;
	}

	@Override
	public ResourceLocation getLocation() {
		return sound.getLocation();
	}

	@Override
	public @Nullable SoundEventAccessor resolve(SoundHandler manager) {
		return sound.resolve(manager);
	}

	@Override
	public net.minecraft.client.audio.Sound getSound() {
		return sound.getSound();
	}

	@Override
	public SoundCategory getSource() {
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
	public AttenuationType getAttenuation() {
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

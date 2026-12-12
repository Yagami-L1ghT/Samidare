package com.l1ght.samidare.client.music.mixin;

import com.l1ght.samidare.client.music.MusicSound;
import com.mojang.blaze3d.audio.Channel;
import java.util.Map;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class SoundBridge {
    private SoundBridge() {}

    @Mixin(SoundManager.class)
    public interface Manager {
        @Accessor("soundEngine")
        SoundEngine samidare$engine();
    }

    @Mixin(SoundEngine.class)
    public interface Engine {
        @Accessor("instanceToChannel")
        Map<SoundInstance, ChannelAccess.ChannelHandle> samidare$channels();
    }

    @Mixin(SoundEngine.class)
    public static abstract class Resume {
        @Inject(method = "resume", at = @At("TAIL"))
        private void samidare$keepNeedlePaused(CallbackInfo ci) {
            ((Engine) this).samidare$channels().forEach((sound, channel) -> {
                if (sound instanceof MusicSound player && player.pausedByPlayer()) channel.execute(Channel::pause);
            });
        }
    }
}

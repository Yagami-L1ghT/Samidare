package com.l1ght.samidare.client.mixin;

import com.l1ght.samidare.client.music.MusicSound;
import com.l1ght.samidare.client.music.PlaybackStream;
import com.mojang.blaze3d.audio.Channel;
import net.minecraft.client.sounds.AudioStream;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Channel.class)
abstract class MusicChannelMixin {
    @Shadow private AudioStream stream;
    @Inject(method = "play", at = @At("RETURN"))
    private void samidare$started(CallbackInfo ci) {
        if (stream instanceof PlaybackStream track) MusicSound.attach(track.owner(), (Channel)(Object)this);
    }
}

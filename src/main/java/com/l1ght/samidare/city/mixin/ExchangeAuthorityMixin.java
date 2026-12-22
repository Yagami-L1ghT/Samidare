package com.l1ght.samidare.city.mixin;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(net.minecraft.server.players.PlayerList.class)
abstract class ExchangeAuthorityMixin {
    @Inject(method={"op(Lnet/minecraft/server/players/NameAndId;)V","deop"},at=@At("RETURN"))
    private void samidare$policy(net.minecraft.server.players.NameAndId profile,CallbackInfo ci) {
        var list=(net.minecraft.server.players.PlayerList)(Object)this;
        var online=list.getPlayer(profile.id());
        if (online!=null) com.l1ght.samidare.terminal.TerminalPolicy.send(online,false);
    }
}

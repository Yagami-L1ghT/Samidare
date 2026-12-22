package com.l1ght.samidare.client.music.mixin;

import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BakedSheetGlyph.class)
public interface Mp3GlyphAccess {
    @Accessor("renderTypes") net.minecraft.client.gui.font.GlyphRenderTypes samidare$types();
    @Accessor("left") float samidare$left();
    @Accessor("right") float samidare$right();
    @Accessor("up") float samidare$up();
    @Accessor("down") float samidare$down();
    @Accessor("u0") float samidare$u0();
    @Accessor("u1") float samidare$u1();
    @Accessor("v0") float samidare$v0();
    @Accessor("v1") float samidare$v1();
}

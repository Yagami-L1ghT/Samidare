package com.l1ght.samidare.client.terminal.mixin;

import java.util.function.Function;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Font.class)
public interface TerminalFontAccess {
    @Accessor("fonts")
    Function<ResourceLocation, FontSet> samidare$getFonts();
}

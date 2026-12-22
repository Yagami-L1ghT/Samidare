package com.l1ght.samidare.city.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Share this frame's actual render queue with the editor's custom ink extractor. */
@Mixin(GuiGraphicsExtractor.class)
public interface BoardGuiAccess {
    @Accessor("guiRenderState") GuiRenderState samidare$boardQueue();
}

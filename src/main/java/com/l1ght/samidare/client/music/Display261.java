package com.l1ght.samidare.client.music;

import com.l1ght.samidare.client.Draw261;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Consumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** LCD vertices are extracted with the base model, then submitted with its handed transform. */
public record Display261(Draw261 panel) implements SpecialModelRenderer<Draw261> {
    public Draw261 extractArgument(ItemStack item) { return panel; }
    public void submit(Draw261 data,PoseStack pose,SubmitNodeCollector collector,int light,int overlay,boolean foil,int outline){
        data.submit(pose,collector);
    }
    public void getExtents(Consumer<Vector3fc> out){
        out.accept(new Vector3f(-2.5f/16,7.25f/16,10.31f/16));
        out.accept(new Vector3f(7f/16,8.75f/16,10.36f/16));
    }
}

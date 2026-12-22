package com.l1ght.samidare.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;

public final class Lines261 {
    public static void box(PoseStack pose,VertexConsumer lines,AABB b,float r,float g,float blue,float a){
        int c=(int)(255*a)<<24|(int)(255*r)<<16|(int)(255*g)<<8|(int)(255*blue);
        ShapeRenderer.renderShape(pose,lines,Shapes.create(b),0,0,0,c,2f);
    }
}

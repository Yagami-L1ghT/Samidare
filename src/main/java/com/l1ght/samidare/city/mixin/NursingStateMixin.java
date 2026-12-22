package com.l1ght.samidare.city.mixin;

import com.l1ght.samidare.client.Nursing261;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.*;

@Mixin(AvatarRenderState.class)
abstract class NursingStateMixin implements Nursing261 {
    @Unique private Direction samidare$dir;
    @Unique private float samidare$length;
    public void samidare$bed(Direction dir,float scale){samidare$dir=dir;samidare$length=scale;}
    public Direction samidare$orientation(){return samidare$dir;}
    public float samidare$bedScale(){return samidare$length;}
}

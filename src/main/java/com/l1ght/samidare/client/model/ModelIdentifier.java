package com.l1ght.samidare.client.model;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;

/** Keep the canonical state, not a string serialization of 170k+ state combinations. */
public record ModelIdentifier(Identifier id, String variant, BlockState state) {
    public static ModelIdentifier standalone(Identifier id){return new ModelIdentifier(id,"standalone");}
    public ModelIdentifier(Identifier id,String variant) {this(id,variant,null);}
    public static ModelIdentifier stateToModelLocation(Identifier id, BlockState state) {return new ModelIdentifier(id,"state",state);}
}

package com.l1ght.samidare.block;

import com.l1ght.samidare.registry.JoineryContent;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** A two-row timber opening, with both render and collision exported from the same design. */
public final class JoineryDoorBlock extends ExportedMultiBlock.Gate {
    private final JoineryContent.Spec spec;

    public JoineryDoorBlock(Properties properties, JoineryContent.Spec spec) {
        super(properties, spec.width(), 2, true, false);
        this.spec = spec;
        woodenSound();
    }

    @Override
    protected double[][] boxes(BlockState state) {
        int part = rowOf(state) * w + colOf(state);
        return (state.getValue(BlockStateProperties.OPEN) ? spec.open() : spec.closed())[part];
    }

    public String model(BlockState state) {
        return spec.id() + (state.getValue(BlockStateProperties.OPEN) ? "_open" : "_closed")
                + "_c" + colOf(state) + "_r" + rowOf(state);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return super.mirror(state, mirror).setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }
}

package com.l1ght.samidare.board;

import com.l1ght.samidare.block.NorenBlock;
import com.l1ght.samidare.block.Props;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

/** Two independent drops on a common rail. Field order is left name, left price, right name, right price. */
public final class MenuNorenBlock extends WritableSignBlock {
    public static final int NAME = 16, PRICE = 12;
    public final boolean indigo;
    public MenuNorenBlock(Properties properties, double[] box, boolean indigo) {
        super(properties.noCollission(), Run.NONE, false, box);
        this.indigo = indigo;
        ink = Board.PALETTE[indigo ? 13 : 10];
        registerDefaultState(defaultBlockState().setValue(Props.HANG, Props.Hang.CENTER));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, Props.HANG);
    }
    @Override public double mountInset(BlockGetter level, BlockPos pos, BlockState state) {
        return NorenBlock.dz(face, state.getValue(Props.HANG)) / 16;
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        var sign = (WritableSignBlockEntity)super.newBlockEntity(pos, state);
        sign.style = BoardStyle.DEFAULT.typeface(BoardStyle.HAND);
        sign.size = 1;
        return sign;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown()) return super.useWithoutItem(state, level, pos, player, hit);
        return NorenBlock.cycle(state, level, pos, player);
    }
    public static boolean valid(String text) {
        if (text.isEmpty()) return true;
        String[] fields = text.split("\n", -1);
        if (fields.length != 4) return false;
        for (int i = 0; i < fields.length; i++) {
            if (!fields[i].equals(BoardStyle.clean(fields[i], limit(i), false))) return false;
        }
        return true;
    }
    public static int limit(int field) { return (field & 1) == 0 ? NAME : PRICE; }
    public static String[] fields(String text) {
        return valid(text) && !text.isEmpty() ? text.split("\n", -1) : new String[]{"", "", "", ""};
    }
}

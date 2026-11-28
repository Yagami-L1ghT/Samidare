package com.l1ght.samidare.board;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class Board {
    public enum Kind {
        SIGN(20, 2, 0xFFFFFF), BLACK(16, 8, 0xF2F2EA), WHITE(16, 8, 0x1E1E1E), STATION(2, 2, 0x202530);

        public final int maxW, maxH, ink;

        Kind(int maxW, int maxH, int ink) {
            this.maxW = maxW;
            this.maxH = maxH;
            this.ink = ink;
        }
    }

    public static final int[] PALETTE = {
            0xC8102E, 0xE8541E, 0xF2B705, 0x2E8B57, 0x00796B, 0x1565C0, 0x0D2C6C, 0x6A1B9A,
            0xD81B60, 0x5D4037, 0x212121, 0x616161, 0xBDBDBD, 0xF5F5F0, 0xF3E5C0, 0x00A3E0};

    public record Rect(BlockPos topLeft, int w, int h, boolean full, Set<BlockPos> cells) {
    }

    public static Direction right(Direction facing) {
        return facing.getCounterClockWise();
    }

    public static Rect find(BlockGetter l, BlockPos start, Kind kind) {
        BlockState s0 = l.getBlockState(start);
        Block block = s0.getBlock();
        Direction f = s0.getValue(HorizontalDirectionalBlock.FACING);
        Direction r = right(f);
        int cap = (kind.maxW + 1) * (kind.maxH + 1);
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> q = new ArrayDeque<>();
        seen.add(start);
        q.add(start);
        int minU = 0, maxU = 0, minV = 0, maxV = 0;
        boolean allLoaded = true;
        while (!q.isEmpty() && seen.size() <= cap) {
            BlockPos p = q.poll();
            int u = (p.getX() - start.getX()) * r.getStepX() + (p.getZ() - start.getZ()) * r.getStepZ();
            int v = p.getY() - start.getY();
            minU = Math.min(minU, u);
            maxU = Math.max(maxU, u);
            minV = Math.min(minV, v);
            maxV = Math.max(maxV, v);
            for (BlockPos n : new BlockPos[]{p.relative(r), p.relative(r.getOpposite()), p.above(), p.below()}) {
                if (seen.contains(n)) continue;
                if (l instanceof LevelReader reader && !reader.hasChunkAt(n)) {
                    allLoaded = false;
                    continue;
                }
                BlockState ns = l.getBlockState(n);
                if (ns.is(block) && ns.getValue(HorizontalDirectionalBlock.FACING) == f) {
                    seen.add(n);
                    q.add(n);
                }
            }
        }
        int w = maxU - minU + 1, h = maxV - minV + 1;
        boolean full = allLoaded && q.isEmpty() && seen.size() == w * h && w <= kind.maxW && h <= kind.maxH;
        return new Rect(start.relative(r, minU).above(maxV), w, h, full, seen);
    }

    public static Rect refresh(Level l, BlockPos pos, Kind kind) {
        Rect rect = find(l, pos, kind);
        if (!rect.full()) {
            for (BlockPos c : rect.cells()) {
                if (l.getBlockEntity(c) instanceof BoardBlockEntity be && (be.w != 0 || be.h != 0)) {
                    be.w = 0;
                    be.h = 0;
                    be.update();
                }
                BlockState state = l.getBlockState(c);
                if (kind == Kind.SIGN && state.getValue(BoardBlock.GLOWING)) l.setBlock(c, state.setValue(BoardBlock.GLOWING, false), Block.UPDATE_CLIENTS);
            }
            return rect;
        }
        if (!(l.getBlockEntity(rect.topLeft()) instanceof BoardBlockEntity tl)) return rect;
        boolean copied = !tl.text.isEmpty();
        for (BlockPos c : rect.cells()) {
            if (c.equals(rect.topLeft()) || !(l.getBlockEntity(c) instanceof BoardBlockEntity be)) continue;
            if (be.w == 0 && be.text.isEmpty()) continue;
            if (!copied && !be.text.isEmpty()) {
                tl.text = be.text;
                tl.color = be.color;
                tl.bg = be.bg;
                tl.glowing = be.glowing;
                tl.size = be.size;
                copied = true;
            }
            be.text = "";
            be.w = 0;
            be.h = 0;
            be.update();
        }
        tl.w = rect.w();
        tl.h = rect.h();
        tl.update();
        return rect;
    }

    public static String validate(Kind kind, Rect rect, String text) {
        if (!rect.full()) return "samidare.board.not_rect";
        if (kind == Kind.STATION) return StationNames.valid(text) ? null : "samidare.board.too_long";
        if (kind != Kind.SIGN) return text.length() > 512 ? "samidare.board.too_long" : null;
        if (rect.h() == 2 && rect.w() % 2 != 0) return "samidare.board.even";
        return text.codePointCount(0, text.length()) > rect.w() / rect.h() ? "samidare.board.too_long" : null;
    }

    public static void syncSign(Level level, Rect rect, BoardBlockEntity board) {
        boolean glow = board.glowing && !board.text.isBlank();
        for (BlockPos cell : rect.cells()) {
            BlockState state = level.getBlockState(cell);
            BlockState styled = state.setValue(BoardBlock.BACKGROUND, board.bg).setValue(BoardBlock.GLOWING, glow);
            if (state != styled) level.setBlock(cell, styled, Block.UPDATE_CLIENTS);
        }
    }

    private Board() {
    }
}

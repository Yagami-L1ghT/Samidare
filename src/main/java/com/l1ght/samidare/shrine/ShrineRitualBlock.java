package com.l1ght.samidare.shrine;

import com.l1ght.samidare.block.BasinWater;
import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.Props;
import com.l1ght.samidare.registry.ShrineContent;
import com.l1ght.samidare.registry.ShrineContent.Kind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;

public final class ShrineRitualBlock extends FacingBlock {
    private final Kind kind;

    public ShrineRitualBlock(Properties properties, Kind kind, double[][] boxes) {
        super(properties, boxes);
        this.kind = kind;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (kind == Kind.BELL || !stack.is(ShrineContent.COIN.get())) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!level.isClientSide()) {
            stack.consume(1, player);
            if (kind == Kind.FORTUNE) {
                player.getInventory().placeItemBackInInventory(ShrineItems.Grade.draw(level.getRandom()).stack());
                level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, .8f, 1.08f);
            } else {
                player.sendOverlayMessage(Component.translatable("message.samidare.shrine.coin_offered"));
                level.playSound(null, pos, SoundEvents.COPPER_HIT, SoundSource.BLOCKS, .85f, 1.55f);
            }
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (kind == Kind.BELL) {
            if (!level.isClientSide()) level.playSound(null, pos, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, .75f, 1.36f);
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }
        if (!player.getMainHandItem().isEmpty() || player.getOffhandItem().is(ShrineContent.COIN.get())) return InteractionResult.PASS;
        if (!level.isClientSide()) player.sendOverlayMessage(Component.translatable(kind == Kind.FORTUNE
                ? "message.samidare.shrine.draw_hint" : "message.samidare.shrine.offer_hint"));
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    public static final class Lit extends FacingBlock {
        public static final BooleanProperty LIT = BlockStateProperties.LIT;
        private final Kind kind;

        public Lit(Properties properties, Kind kind, double[][] boxes) {
            super(properties, boxes);
            this.kind = kind;
            registerDefaultState(defaultBlockState().setValue(LIT, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(LIT);
        }

        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                Player player, InteractionHand hand, BlockHitResult hit) {
            if (kind != Kind.INCENSE || !stack.is(ShrineContent.INCENSE.get()))
                return InteractionResult.TRY_WITH_EMPTY_HAND;
            if (!level.isClientSide() && !state.getValue(LIT)) {
                level.setBlock(pos, state.setValue(LIT, true), UPDATE_ALL);
                level.scheduleTick(pos, this, 20 * 90);
                stack.consume(1, player);
                level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, .45f, 1.18f);
            }
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
            if (kind == Kind.INCENSE) {
                if (player.getOffhandItem().is(ShrineContent.INCENSE.get())) return InteractionResult.PASS;
                if (!level.isClientSide()) player.sendOverlayMessage(Component.translatable(state.getValue(LIT)
                        ? "message.samidare.shrine.incense_burning" : "message.samidare.shrine.incense_hint"));
            } else if (!level.isClientSide()) {
                level.setBlock(pos, state.cycle(LIT), UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, .5f, 1.16f);
            }
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }

        @Override
        protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            if (kind == Kind.INCENSE && state.getValue(LIT)) level.setBlock(pos, state.setValue(LIT, false), UPDATE_ALL);
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (kind == Kind.INCENSE && state.getValue(LIT) && random.nextInt(4) == 0)
                level.addParticle(ParticleTypes.SMOKE, pos.getX() + .5 + (random.nextDouble() - .5) * .12,
                        pos.getY() + .84, pos.getZ() + .5 + (random.nextDouble() - .5) * .12, 0, .045, 0);
        }
    }

    public static final class Basin extends FacingBlock implements BasinWater.Fixture {
        public static final BooleanProperty FILLED = BooleanProperty.create("filled");

        public Basin(Properties properties, double[][] boxes) {
            super(properties, boxes);
            registerDefaultState(defaultBlockState().setValue(FILLED, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(FILLED);
        }

        @Override
        protected FluidState getFluidState(BlockState state) {
            return state.getValue(FILLED) ? BasinWater.state(BasinWater.Basin.SHRINE_CHOZU, state.getValue(FACING)) : super.getFluidState(state);
        }

        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                Player player, InteractionHand hand, BlockHitResult hit) {
            boolean filled = state.getValue(FILLED);
            if (!stack.is(filled ? Items.BUCKET : Items.WATER_BUCKET)) return InteractionResult.TRY_WITH_EMPTY_HAND;
            if (!level.isClientSide()) {
                level.setBlock(pos, state.setValue(FILLED, !filled), UPDATE_ALL);
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player,
                        new ItemStack(filled ? Items.WATER_BUCKET : Items.BUCKET)));
                level.playSound(null, pos, filled ? SoundEvents.BUCKET_FILL : SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, .8f, 1);
            }
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }
    }

    public static final class FortuneRack extends FacingBlock implements net.minecraft.world.level.block.EntityBlock, com.l1ght.samidare.port.Removal {
        public static final IntegerProperty TIES = IntegerProperty.create("ties", 0, 4);
        private static final double[][] PAPER = {{4.42, 12.0}, {9.5, 8.1}, {11.74, 12.0}, {6.55, 4.0}};

        public FortuneRack(Properties properties, double[][] boxes) {
            super(properties, boxes);
            registerDefaultState(defaultBlockState().setValue(TIES, 0).setValue(Props.CONN4, Props.Conn.SINGLE));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(TIES, Props.CONN4);
        }

        public BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
            var front = state.getValue(FACING);
            return state.setValue(Props.CONN4, Props.Conn.of(port(state, level, pos, front.getClockWise()),
                    port(state, level, pos, front.getCounterClockWise())));
        }

        private boolean port(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
            var adjacent = pos.relative(side);
            if (level instanceof net.minecraft.world.level.LevelReader reader && !reader.hasChunkAt(adjacent)) {
                var conn = state.getValue(Props.CONN4);
                return conn == Props.Conn.MIDDLE || (side == state.getValue(FACING).getClockWise()
                        ? conn == Props.Conn.RIGHT : conn == Props.Conn.LEFT);
            }
            var other = level.getBlockState(adjacent);
            return other.is(this) && other.getValue(FACING).getAxis() == state.getValue(FACING).getAxis();
        }

        @Override
        protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
            if (mirror == net.minecraft.world.level.block.Mirror.NONE) return state;
            return super.mirror(state, mirror).setValue(Props.CONN4, switch (state.getValue(Props.CONN4)) {
                case LEFT -> Props.Conn.RIGHT;
                case RIGHT -> Props.Conn.LEFT;
                default -> state.getValue(Props.CONN4);
            });
        }

        @Override
        public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new FortuneRackEntity(pos, state);
        }

        private static FortuneRackEntity storage(ServerLevel level, BlockPos pos) {
            return level.getChunkAt(pos).getBlockEntity(pos, net.minecraft.world.level.chunk.LevelChunk.EntityCreationType.IMMEDIATE)
                    instanceof FortuneRackEntity rack ? rack : null;
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            var state = super.getStateForPlacement(context);
            Direction face = context.getClickedFace();
            if (face.getAxis().isHorizontal()) {
                var neighbor = context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite()));
                if (neighbor.is(this) && neighbor.getValue(FACING).getAxis() != face.getAxis()) {
                    state = state.setValue(FACING, neighbor.getValue(FACING));
                }
            }
            return connect(state, context.getLevel(), context.getClickedPos());
        }

        @Override
        protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
            return connect(state, level, pos);
        }

        @Override
        protected double[][] boxes(BlockState state) {
            var join = state.getValue(Props.CONN4);
            boolean west = join == Props.Conn.LEFT || join == Props.Conn.MIDDLE;
            boolean east = join == Props.Conn.RIGHT || join == Props.Conn.MIDDLE;
            if (!west && !east) return boxes;
            double[][] fitted = java.util.Arrays.stream(boxes).map(double[]::clone).toArray(double[][]::new);
            for (int i : new int[]{0, 3, 4, 5, 6}) {
                if (west) fitted[i][0] = 0;
                if (east) fitted[i][3] = 16;
            }
            if (west) {
                fitted[1][0] = 0;
                fitted[1][3] = .655;
            }
            if (east) {
                fitted[2][0] = 15.345;
                fitted[2][3] = 16;
            }
            return fitted;
        }

        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                Player player, InteractionHand hand, BlockHitResult hit) {
            if (!(stack.getItem() instanceof ShrineItems.Omikuji) || !player.mayBuild()
                    || !level.mayInteract(player, pos)) return InteractionResult.TRY_WITH_EMPTY_HAND;
            if (level instanceof ServerLevel server) {
                int ties = state.getValue(TIES);
                if (ties == 4) {
                    player.sendOverlayMessage(Component.translatable("message.samidare.shrine.rack_full"));
                } else if (storage(server, pos) instanceof FortuneRackEntity rack
                        && server.setBlock(pos, state.setValue(TIES, ties + 1), UPDATE_ALL)) {
                    rack.tie(player.getUUID(), stack);
                    stack.consume(1, player);
                    level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, .75f, 1.16f);
                }
            }
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            int ties = state.getValue(TIES);
            if (ties == 0 || !player.getMainHandItem().isEmpty() || player.getOffhandItem().getItem() instanceof ShrineItems.Omikuji)
                return InteractionResult.PASS;
            if (level instanceof ServerLevel server && player instanceof net.minecraft.server.level.ServerPlayer user) {
                var rack = storage(server, pos);
                int legacy = ties - (rack == null ? 0 : rack.size());
                var offset = hit.getLocation().subtract(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
                var right = state.getValue(FACING).getClockWise();
                double x = 8 + 16 * (offset.x * right.getStepX() + offset.z * right.getStepZ()), y = offset.y * 16;
                int selected = 0;
                double best = Double.POSITIVE_INFINITY;
                for (int i = 0; i < ties; i++) {
                    double distance = Math.hypot(x - PAPER[i][0], y - PAPER[i][1]);
                    if (distance < best) { selected = i; best = distance; }
                }
                if (rack == null || selected < legacy || selected - legacy >= rack.size()) {
                    player.sendOverlayMessage(Component.translatable("message.samidare.shrine.old_tie"));
                } else {
                    int index = selected - legacy;
                    var slip = rack.slip(index);
                    if (!player.isShiftKeyDown()) ShrinePackets.readFortune(user, ((ShrineItems.Omikuji) slip.item().getItem()).grade());
                    else if (!player.mayBuild() || !level.mayInteract(player, pos) || !slip.owner().equals(player.getUUID())
                            && !player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) {
                        player.sendOverlayMessage(Component.translatable("message.samidare.ema.owner_only"));
                    } else if (level.setBlock(pos, state.setValue(TIES, ties - 1), UPDATE_ALL)) {
                        player.getInventory().placeItemBackInInventory(rack.untie(index));
                    }
                }
            }
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }

        @Override
        public void samidare$removed(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
            if (!level.isClientSide() && !replacement.is(this) && level.getBlockEntity(pos) instanceof FortuneRackEntity rack) {
                for (var slip : rack.slips()) popResource(level, pos, slip.item().copy());
            }
        }
    }
}

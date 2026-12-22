package com.l1ght.samidare.terminal;

import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.GroundLitterBlock;
import com.l1ght.samidare.block.MultiBlock;
import com.l1ght.samidare.block.ParkAccessRailBlock;
import com.l1ght.samidare.block.ParkRampBlock;
import com.l1ght.samidare.registry.ParkAssets;
import com.l1ght.samidare.registry.ParkEntrance;
import com.l1ght.samidare.registry.SamidareContent;
import com.l1ght.samidare.registry.ShrineContent;
import com.l1ght.samidare.registry.TramKit;
import com.l1ght.samidare.shrine.EmaWallBlockEntity;
import com.l1ght.samidare.urban.StreetBlock;
import com.l1ght.samidare.urban.StreetKit;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.util.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;

/** The same relative block placements drive the preview and the on-site guide. */
public final class BuildExamples {
    public record Cell(BlockPos at, BlockState state) {}

    /** World data that is part of the lesson but isn't encoded in the block state. */
    public sealed interface Detail permits HungEma, LitterLayers {
        boolean matches(BlockEntity entity);
        BlockEntity preview(BlockPos pos, BlockState state);
    }

    enum HungEma implements Detail {
        INSTANCE;

        @Override public boolean matches(BlockEntity entity) {
            return entity instanceof EmaWallBlockEntity wall && wall.occupied() != 0;
        }

        @Override public BlockEntity preview(BlockPos pos, BlockState state) {
            var wall = new EmaWallBlockEntity(pos, state);
            for (int slot : new int[]{8, 15, 19}) wall.put(slot, new ItemStack(ShrineContent.EMA.get()));
            return wall;
        }
    }

    record LitterLayers(List<GroundLitterBlock.Material> layers) implements Detail {
        @Override public boolean matches(BlockEntity entity) {
            if (!(entity instanceof GroundLitterBlock.Entity litter)) return false;
            var mound = litter.mound();
            if (mound.size() < layers.size()) return false;
            for (int layer = 0; layer < layers.size(); layer++) {
                if (mound.layer(layer) != layers.get(layer)) return false;
            }
            return true;
        }

        @Override public BlockEntity preview(BlockPos pos, BlockState state) {
            return GroundLitterBlock.Entity.preview(pos, state, layers);
        }
    }

    /** The face to actually right-click, distinct from the resulting block's orientation. */
    public record Attachment(BlockPos support, Direction face) {
        Attachment at(BlockPos origin, Rotation turn) {
            return new Attachment(origin.offset(support.rotate(turn)), turn.rotate(face));
        }

        public Component label() {
            return Component.translatable("terminal.samidare.face." + face.getName());
        }
    }

    public record Step(BlockPos at, Item material, String instruction, List<Cell> cells,
                       List<Property<?>> required, boolean platform, Detail detail, Attachment attachment) {
        Step(BlockPos at, Item material, String instruction, List<Cell> cells, List<Property<?>> required, boolean platform) {
            this(at, material, instruction, cells, required, platform, null, null);
        }
        Step(BlockPos at, Item material, String instruction, List<Cell> cells, List<Property<?>> required, boolean platform,
                Detail detail) {
            this(at, material, instruction, cells, required, platform, detail, null);
        }
        Step clickFrom(Direction face) {
            return new Step(at, material, instruction, cells, required, platform, detail,
                    new Attachment(at.relative(face.getOpposite()), face));
        }
        public Attachment attachmentAt(BlockPos origin, Direction direction) {
            return attachment == null ? null : attachment.at(origin, rotation(direction));
        }
        public Component hint(Direction direction) {
            var mount = attachmentAt(BlockPos.ZERO, direction);
            if (mount != null) {
                return Component.translatable("terminal.samidare.step." + instruction, material.getDefaultInstance().getHoverName(), mount.label());
            }
            var state = cells.getFirst().state;
            Component facing = state.hasProperty(FacingBlock.FACING)
                    ? Component.translatable("terminal.samidare.direction." + rotation(direction).rotate(state.getValue(FacingBlock.FACING)).getName())
                    : Component.empty();
            return Component.translatable("terminal.samidare.step." + instruction, material.getDefaultInstance().getHoverName(), facing);
        }

        public BlockPos target(BlockPos origin, Direction direction) {
            return origin.offset(at.rotate(rotation(direction)));
        }

        public Component placementHint(LevelReader level, BlockPos origin, Direction direction) {
            if (platform) return null;
            var turn = rotation(direction);
            for (var cell : cells) {
                var pos = origin.offset(cell.at.rotate(turn));
                if (!level.hasChunkAt(pos)) continue;
                var actual = level.getBlockState(pos);
                var expected = cell.state.rotate(turn);
                if (!actual.is(expected.getBlock())) continue;
                if (required.contains(FacingBlock.FACING) && actual.getValue(FacingBlock.FACING) != expected.getValue(FacingBlock.FACING)) {
                    return Component.translatable("terminal.samidare.placed_wrong_direction",
                            Component.translatable("terminal.samidare.direction." + expected.getValue(FacingBlock.FACING).getName()));
                }
                if (expected.getBlock() instanceof StreetBlock street && !street.sameAccessProfile(expected, actual)) {
                    return Component.translatable("terminal.samidare.placed_wrong_height");
                }
            }
            return null;
        }

        public boolean matches(LevelReader level, BlockPos origin, Direction direction) {
            var turn = rotation(direction);
            for (var cell : cells) {
                var pos = origin.offset(cell.at.rotate(turn));
                if (!level.hasChunkAt(pos)) return false;
                var actual = level.getBlockState(pos);
                if (platform && !(actual.isCollisionShapeFullBlock(level, pos) && actual.isFaceSturdy(level, pos, Direction.UP))) return false;
                if (platform) continue;
                var expected = cell.state.rotate(turn);
                if (!actual.is(expected.getBlock())) return false;
                if (expected.getBlock() instanceof StreetBlock street && !street.sameAccessProfile(expected, actual)) return false;
                for (var property : required) {
                    if (!actual.getValue(property).equals(expected.getValue(property))) return false;
                }
            }
            return detail == null || detail.matches(level.getBlockEntity(origin.offset(cells.getFirst().at.rotate(turn))));
        }
    }

    public record Example(String id, String title, Component subject, List<Step> steps, Direction front) {
        Example(String id, String title, Component subject, List<Step> steps) {
            this(id, title, subject, List.copyOf(steps), Direction.SOUTH);
        }

        Example(String id, String title, Item subject, List<Step> steps) {
            this(id, title, subject.getDefaultInstance().getHoverName(), steps);
        }

        public Component name() {
            return Component.translatable("terminal.samidare.example." + title, subject);
        }

        public AABB bounds(Direction direction) {
            var turn = rotation(direction);
            AABB bounds = new AABB(BlockPos.ZERO);
            for (var step : steps) {
                for (var cell : step.cells) bounds = bounds.minmax(new AABB(cell.at.rotate(turn)));
            }
            return bounds;
        }

        public boolean validOrigin(LevelReader level, BlockPos support, Direction direction) {
            if (!level.hasChunkAt(support) || !level.getBlockState(support).isFaceSturdy(level, support, Direction.UP)) return false;
            var turn = rotation(direction);
            var origin = support.above();
            for (var step : steps) {
                for (var cell : step.cells) {
                    var at = origin.offset(cell.at.rotate(turn));
                    if (level.isOutsideBuildHeight(at) || !level.getWorldBorder().isWithinBounds(at)) return false;
                    if (!level.hasChunkAt(at)) continue;
                    var present = level.getBlockState(at);
                    if (!present.is(cell.state.getBlock()) && !(step.platform && present.isCollisionShapeFullBlock(level, at))
                            && (!present.canBeReplaced() || !present.getFluidState().isEmpty())) return false;
                }
            }
            return true;
        }
    }

    private record Index(Map<String, Example> byId, Map<Identifier, List<Example>> byBlock) {}

    private static final class Loaded {
        static final Index INDEX = index();
    }

    private BuildExamples() {}

    public static Example get(String id) { return Loaded.INDEX.byId.get(id); }

    public static List<Example> forBlock(Identifier id) {
        return Loaded.INDEX.byBlock.getOrDefault(id, List.of());
    }

    public static void prepare() {
        Util.backgroundExecutor().execute(() -> {
            try {
                get("ramp");
            } catch (RuntimeException | LinkageError error) {
                com.mojang.logging.LogUtils.getLogger().error("Cannot prepare Samidare build examples", error);
            }
        });
    }

    public static Rotation rotation(Direction direction) {
        return switch (direction) {
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            case WEST -> Rotation.CLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    private static Index index() {
        var examples = new ArrayList<Example>();
        examples.add(ramp());
        var stairs = state(ParkEntrance.STEPS).setValue(FacingBlock.FACING, Direction.NORTH);
        examples.add(new Example("park_steps", "park_steps", item(ParkEntrance.STEPS), List.of(
                step(BlockPos.ZERO, stairs, item(ParkEntrance.STEPS), "stairs", FacingBlock.FACING),
                step(new BlockPos(1, 0, 0), stairs, item(ParkEntrance.STEPS), "stairs_side", FacingBlock.FACING),
                step(new BlockPos(-1, 0, 0), ParkEntrance.PLANTER, "join"),
                step(new BlockPos(-1, 0, 1), ParkEntrance.PLANTER, "join"),
                step(new BlockPos(2, 0, 0), ParkEntrance.PLANTER, "join"),
                step(new BlockPos(2, 0, 1), ParkEntrance.PLANTER, "join"))));
        examples.add(corner(ParkEntrance.PLANTER, "planter"));
        examples.add(corner("aero_jelly_glass_brick", "glass_corner"));
        SamidareContent.AURORA_GLASS.forEach(id -> examples.add(corner(id, "glass_corner")));
        examples.add(new Example("aero_jelly_glass", "glass_wall", item("aero_jelly_glass"), List.of(
                facingStep(BlockPos.ZERO, "aero_jelly_glass", "align"),
                facingStep(new BlockPos(1, 0, 0), "aero_jelly_glass", "join"),
                facingStep(new BlockPos(0, 1, 0), "aero_jelly_glass", "stack"),
                facingStep(new BlockPos(1, 1, 0), "aero_jelly_glass", "join"))));

        StreetKit.blocks().forEach((id, spec) -> {
            var rule = spec.connection();
            if (spec.successor() != null || rule == null) return;
            if (rule.type().equals("yard_wall")) {
                String pier = "yard_wall_gate_pier_" + id.substring("garden_wall_".length());
                examples.add(yard(id, pier));
            } else if (rule.type().equals("tall_window") && spec.mount().equals("free")) {
                examples.add(streetRow(id, spec, "window"));
            } else if (rule.type().equals("line") && spec.mount().equals("free")) {
                examples.add(streetRow(id, spec, id.contains("window") ? "window" : "facade_row"));
            } else if (rule.type().equals("sheet") && spec.mount().equals("free")) {
                examples.add(new Example(id, "glazing", item(id), List.of(
                        streetStep(BlockPos.ZERO, id, spec.defaultForm(), "align"),
                        streetStep(new BlockPos(1, 0, 0), id, spec.defaultForm(), "join"),
                        streetStep(new BlockPos(0, 1, 0), id, spec.defaultForm(), "stack"),
                        streetStep(new BlockPos(1, 1, 0), id, spec.defaultForm(), "join"))));
            } else if (id.startsWith("urban_hedge_bed_") || id.equals("street_median_planter")) {
                examples.add(corner(id, "planter"));
            } else if (rule.type().equals("mask") && id.contains("guardrail")) {
                examples.add(corner(id, "rail_corner"));
            }
        });
        for (var tram : TramKit.LIVERIES) examples.add(train(tram[0]));
        examples.add(train("s0"));
        examples.add(train("n700s"));
        for (int module : new int[]{1, 3}) {
            for (String material : List.of("", "stone_")) {
                String prefix = "torii_" + (module == 1 ? "small_" : "large_") + material;
                examples.add(torii(prefix, module, "", "torii"));
                examples.add(torii(prefix, module, "roof_", "torii_tiled"));
                examples.add(torii(prefix, module, "plaque_", "torii_plaque"));
            }
        }
        KitExamples.addTo(examples);
        BuildingExamples.addTo(examples);
        InfrastructureExamples.addTo(examples);

        var byId = new HashMap<String, Example>();
        var byBlock = new HashMap<Identifier, List<Example>>();
        for (var example : examples) {
            if (byId.putIfAbsent(example.id, example) != null) throw new IllegalStateException("Duplicate build example: " + example.id);
            var participants = example.steps.stream().flatMap(step -> {
                var blocks = step.cells.stream().map(cell -> cell.state.getBlock());
                return step.material instanceof BlockItem item ? java.util.stream.Stream.concat(blocks, java.util.stream.Stream.of(item.getBlock())) : blocks;
            }).flatMap(block -> {
                        var id = BuiltInRegistries.BLOCK.getKey(block);
                        if (!id.getPath().endsWith("_static")) return java.util.stream.Stream.of(id);
                        return java.util.stream.Stream.of(id, id.withPath(path -> path.substring(0, path.length() - "_static".length())));
                    }).distinct();
            participants.forEach(id -> byBlock.computeIfAbsent(id, key -> new ArrayList<>()).add(example));
        }
        byBlock.replaceAll((key, value) -> List.copyOf(value));
        return new Index(Map.copyOf(byId), Map.copyOf(byBlock));
    }

    private static Example ramp() {
        var low = state(ParkEntrance.LOW).setValue(FacingBlock.FACING, Direction.NORTH);
        var middle = state(ParkEntrance.MIDDLE).setValue(FacingBlock.FACING, Direction.NORTH);
        var high = state(ParkEntrance.HIGH).setValue(FacingBlock.FACING, Direction.NORTH);
        var landing = Blocks.SMOOTH_STONE.defaultBlockState();
        var flat = ParkEntrance.HANDRAIL.get().defaultBlockState()
                .setValue(ParkAccessRailBlock.EAST_LANE, true).setValue(ParkAccessRailBlock.SOUTH_LANE, true);
        var steps = new ArrayList<Step>();
        var segments = List.of(low, middle, high);
        var names = List.of("low", "middle", "high");
        for (int i = 0; i < segments.size(); i++) {
            var state = segments.get(i);
            steps.add(step(new BlockPos(0, 0, i), state, state.getBlock().asItem(), names.get(i), FacingBlock.FACING));
        }
        for (int x = 0; x <= 1; x++) {
            var at = new BlockPos(x, 0, 3);
            steps.add(new Step(at, Blocks.SMOOTH_STONE.asItem(), x == 0 ? "landing" : "landing_side",
                    List.of(new Cell(at, landing)), List.of(), true));
        }
        var rail = item(ParkEntrance.RAIL);
        for (int i = 0; i < segments.size(); i++) {
            steps.add(step(new BlockPos(0, 0, i), segments.get(i).setValue(ParkRampBlock.RIGHT_RAIL, true),
                    rail, "rail_" + names.get(i), FacingBlock.FACING, ParkRampBlock.RIGHT_RAIL));
        }
        steps.add(step(new BlockPos(0, 1, 3), flat, rail, "corner", ParkAccessRailBlock.EAST_LANE, ParkAccessRailBlock.SOUTH_LANE));
        steps.add(step(new BlockPos(1, 1, 3), flat, rail, "return", ParkAccessRailBlock.EAST_LANE, ParkAccessRailBlock.SOUTH_LANE));
        return new Example("ramp", "ramp", item(ParkEntrance.LOW), List.copyOf(steps));
    }

    private static Example corner(String id, String title) {
        return new Example(id, title, item(id), List.of(step(BlockPos.ZERO, id, "start"),
                step(new BlockPos(1, 0, 0), id, "join"),
                step(new BlockPos(2, 0, 0), id, "join"),
                step(new BlockPos(2, 0, 1), id, "turn")));
    }

    private static Example yard(String wall, String pier) {
        String gate = "garden_single_gate";
        var steps = new ArrayList<Step>();
        for (int y = 0; y <= 1; y++) {
            steps.add(step(new BlockPos(0, y, 0), wall, y == 0 ? "start" : "stack"));
            steps.add(step(new BlockPos(1, y, 0), pier, "join"));
            steps.add(step(new BlockPos(3, y, 0), pier, "gate_gap"));
            steps.add(step(new BlockPos(4, y, 0), wall, "join"));
            steps.add(step(new BlockPos(4, y, 1), wall, "turn"));
        }
        steps.add(streetStep(new BlockPos(2, 0, 0), gate, "closed", "gate"));
        steps.add(streetStep(new BlockPos(2, 1, 0), gate, "upper_closed", "gate_upper"));
        return new Example(wall, "yard", item(wall), List.copyOf(steps));
    }

    private static Example torii(String prefix, int size, String lintel, String title) {
        String roof = lintel.equals("roof_") ? lintel : "";
        var steps = new ArrayList<Step>();
        for (int x : new int[]{0, size * 2}) {
            steps.add(toriiPart(prefix, "plinth", x, 0, Direction.SOUTH, x == 0 ? "align" : "torii_gap"));
            steps.add(toriiPart(prefix, "pillar", x, size, Direction.SOUTH, "torii_stack"));
            steps.add(toriiPart(prefix, "nuki_cross", x, size * 2, Direction.SOUTH, "torii_stack"));
            steps.add(toriiPart(prefix, roof + "pillar_top", x, size * 3, Direction.SOUTH, "torii_stack"));
        }
        steps.add(toriiPart(prefix, lintel.equals("plaque_") ? "plaque_nuki" : "beam",
                size, size * 2, Direction.SOUTH, "torii_beam"));
        steps.add(toriiPart(prefix, "nuki_tip", -size, size * 2, Direction.SOUTH, "torii_tip"));
        steps.add(toriiPart(prefix, "nuki_tip", size * 3, size * 2, Direction.NORTH, "torii_tip"));
        steps.add(toriiPart(prefix, lintel + "kasagi", size, size * 3, Direction.SOUTH, "torii_beam"));
        steps.add(toriiPart(prefix, roof + "upswept_tip", -size, size * 3, Direction.SOUTH, "torii_tip"));
        steps.add(toriiPart(prefix, roof + "upswept_tip", size * 3, size * 3, Direction.NORTH, "torii_tip"));
        return new Example(prefix + title, title,
                item(prefix + "plinth"), List.copyOf(steps));
    }

    private static Step toriiPart(String prefix, String part, int x, int y, Direction facing, String hint) {
        var id = prefix + part;
        int lift = ParkAssets.ASSEMBLIES.stream().filter(spec -> spec.id().equals(id)).findFirst().orElseThrow()
                .forms().getFirst().anchorY();
        var state = state(id).setValue(FacingBlock.FACING, facing);
        var index = state.getBlock().getStateDefinition().getProperty("part");
        var at = new BlockPos(x, y + lift, 0);
        return index == null ? step(at, state, item(id), hint, FacingBlock.FACING)
                : step(at, state, item(id), hint, FacingBlock.FACING, index);
    }

    private static Example train(String id) {
        String path = "/data/samidare/structure/static_train_" + id + ".nbt";
        try (var input = Objects.requireNonNull(BuildExamples.class.getResourceAsStream(path), path)) {
            var template = NbtIo.readCompressed(input, NbtAccounter.unlimitedHeap());
            var palette = template.getListOrEmpty("palette");
            var states = new ArrayList<BlockState>();
            for (int i = 0; i < palette.size(); i++) {
                var state = NbtUtils.readBlockState(BuiltInRegistries.BLOCK, palette.getCompoundOrEmpty(i));
                if (state.isAir()) throw new IllegalStateException("Missing state in " + path + ": " + palette.getCompoundOrEmpty(i));
                states.add(state);
            }
            var parts = template.getListOrEmpty("blocks");
            var cells = new HashMap<BlockPos, BlockState>();
            for (int i = 0; i < parts.size(); i++) {
                var part = parts.getCompoundOrEmpty(i);
                var pos = part.getListOrEmpty("pos");
                cells.put(new BlockPos(pos.getInt(0).orElse(0), pos.getInt(1).orElse(0), pos.getInt(2).orElse(0)), states.get(part.getIntOr("state", 0)));
            }
            var steps = new ArrayList<Step>();
            var order = Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparingInt(BlockPos::getZ).thenComparingInt(BlockPos::getX);
            for (var at : cells.keySet().stream().sorted(order).toList()) {
                var state = cells.get(at);
                var item = state.getBlock().asItem();
                if (item == net.minecraft.world.item.Items.AIR) {
                    var key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
                    var entry = SamidareContent.ITEMS_BY_ID.get(key.getPath().replaceFirst("_static$", ""));
                    item = Objects.requireNonNull(entry, "Missing train part item " + key).get();
                }
                if (state.getBlock() instanceof DoorBlock) {
                    if (state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) continue;
                    var pair = List.of(new Cell(at, state), new Cell(at.above(), cells.get(at.above())));
                    steps.add(new Step(at, item, "train_door", pair,
                            List.of(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.DOUBLE_BLOCK_HALF), false));
                } else {
                    var required = state.getProperties().stream().filter(prop -> List.of("facing", "axis").contains(prop.getName())).toList();
                    steps.add(new Step(at, item, state.hasProperty(FacingBlock.FACING) ? "train_facing" : "train_part",
                            List.of(new Cell(at, state)), required, false));
                }
            }
            return new Example("train_" + id, "train." + id, steps.getFirst().material.getDefaultInstance().getHoverName(), List.copyOf(steps));
        } catch (IOException error) {
            throw new IllegalStateException("Cannot read " + path, error);
        }
    }

    private static Example streetRow(String id, StreetKit.Spec spec, String title) {
        return new Example(id, title, item(id), List.of(
                streetStep(BlockPos.ZERO, id, spec.defaultForm(), "align"),
                streetStep(new BlockPos(1, 0, 0), id, spec.defaultForm(), "join"),
                streetStep(new BlockPos(2, 0, 0), id, spec.defaultForm(), "join")));
    }

    private static Step streetStep(BlockPos at, String id, String form, String hint) {
        var street = (StreetBlock) state(id).getBlock();
        return step(at, street.state(form, Direction.SOUTH), item(id), hint, FacingBlock.FACING);
    }

    private static Step facingStep(BlockPos at, String id, String hint) {
        return step(at, state(id).setValue(FacingBlock.FACING, Direction.SOUTH), item(id), hint, FacingBlock.FACING);
    }

    static Step step(BlockPos at, String id, String hint) {
        return step(at, state(id), item(id), hint);
    }

    static Step step(BlockPos at, BlockState state, Item item, String hint, Property<?>... required) {
        var cells = new ArrayList<Cell>();
        if (state.getBlock() instanceof MultiBlock multi) {
            var positions = multi.cells(state, at);
            for (int i = 0; i < positions.size(); i++) cells.add(new Cell(positions.get(i), multi.memberAt(state, i)));
        } else {
            cells.add(new Cell(at, state));
        }
        return new Step(at, item, hint, List.copyOf(cells), List.of(required), false);
    }

    static BlockState state(String id) {
        return Objects.requireNonNull(SamidareContent.BLOCKS_BY_ID.get(id), "Unknown example block " + id).get().defaultBlockState();
    }
    static Item item(String id) { return state(id).getBlock().asItem(); }
}

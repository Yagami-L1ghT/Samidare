package com.l1ght.samidare.urban;

import com.l1ght.samidare.registry.SamidareContent;
import static com.l1ght.samidare.urban.UrbanParts.Placement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

final class UrbanPlacement {
    private static final int WRITE = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final Direction[] AROUND = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static final ThreadLocal<Boolean> WRITING = ThreadLocal.withInitial(() -> false);

    private UrbanPlacement() {}

    static List<Placement> parts(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof UrbanCell cell ? cell.parts() : List.of();
    }

    static boolean canInstall(Level level, Placement part, Placement old, boolean attach) {
        for (int[] cell : part.model().cells()) {
            BlockPos pos = part.position(cell);
            if (!level.getWorldBorder().isWithinBounds(pos) || level.isOutsideBuildHeight(pos)) return false;
            if (level.getBlockEntity(pos) instanceof UrbanCell entity) {
                boolean wasPart = old != null && entity.parts().contains(old);
                if (!attach && !wasPart) return false;
                if (entity.parts().stream().anyMatch(p -> !p.equals(old) && p.anchor().equals(part.anchor())
                        && p.model().family().equals(part.model().family()))) return false;
            } else if (!level.getBlockState(pos).canBeReplaced()) return false;
        }
        return true;
    }

    static void install(ServerLevel level, Placement part) {
        Placement resolved = connected(level, part);
        if (!canInstall(level, resolved, null, true)) resolved = part;
        update(level, null, resolved);
        updateNear(level, part.anchor());
    }

    static void replace(ServerLevel level, Placement old, Placement next) {
        if (old.equals(next)) return;
        if (!canInstall(level, next, old, true)) return;
        if (!fitsEntities(level, next)) return;
        update(level, old, next);
        updateNear(level, old.anchor());
    }

    static void remove(ServerLevel level, Placement part, BlockPos clicked, boolean drop) {
        update(level, part, null);
        if (drop) {
            var item = UrbanBlock.item(part.recipe());
            if (!item.isEmpty()) Block.popResource(level, clicked, item);
        }
        updateNear(level, part.anchor());
    }

    static boolean isWriting() { return WRITING.get(); }

    static boolean fitsEntities(Level level, Placement placement) {
        if (UrbanParts.family(placement.model().family()).ghost()) return true;
        for (int[] cell : placement.model().cells()) {
            var pos = placement.position(cell);
            var collision = UrbanParts.shape(cell[4], placement.turns());
            if (!collision.isEmpty() && !level.isUnobstructed(null, collision.move(pos.getX(), pos.getY(), pos.getZ()))) return false;
        }
        return true;
    }

    static void clearRemovedCell(ServerLevel level, BlockPos pos, List<Placement> removed) {
        for (var placement : removed) {
            update(level, placement, null);
            updateNear(level, placement.anchor());
        }
        updateNear(level, pos);
    }

    private static void update(ServerLevel level, Placement old, Placement next) {
        var touched = new LinkedHashMap<BlockPos, ArrayList<Placement>>();
        if (old != null) for (int[] cell : old.model().cells()) {
            var pos = old.position(cell);
            var entries = new ArrayList<>(parts(level, pos));
            if (entries.remove(old)) touched.put(pos, entries);
        }
        if (next != null) for (int[] cell : next.model().cells()) {
            var pos = next.position(cell);
            touched.computeIfAbsent(pos, p -> new ArrayList<>(parts(level, p))).add(next);
        }
        WRITING.set(true);
        try {
            touched.forEach((position, entries) -> write(level, position, entries, true));
        } finally {
            WRITING.remove();
        }
    }

    static void write(ServerLevel level, BlockPos pos, List<Placement> entries, boolean send) {
        if (entries.isEmpty()) {
            if (level.getBlockState(pos).getBlock() instanceof UrbanBlock) level.setBlock(pos, Blocks.AIR.defaultBlockState(), WRITE);
            return;
        }
        if (!(level.getBlockEntity(pos) instanceof UrbanCell)) {
            var owner = entries.stream().filter(p -> p.anchor().equals(pos)).findFirst().orElse(entries.getFirst());
            var block = SamidareContent.BLOCKS_BY_ID.get(owner.model().family());
            Block actual = block == null ? SamidareContent.URBAN_PART_CELL.get() : block.get();
            if (!(actual instanceof UrbanBlock)) actual = SamidareContent.URBAN_PART_CELL.get();
            level.setBlock(pos, actual.defaultBlockState(), send ? WRITE : Block.UPDATE_KNOWN_SHAPE);
        }
        if (level.getBlockEntity(pos) instanceof UrbanCell cell) {
            cell.change(entries, send);
            if (!send) cell.setChanged();
        }
    }

    private static void updateNear(ServerLevel level, BlockPos anchor) {
        Set<Placement> nearby = new LinkedHashSet<>(parts(level, anchor));
        for (Direction d : Direction.values()) if (level.hasChunkAt(anchor.relative(d))) nearby.addAll(parts(level, anchor.relative(d)));
        for (var p : nearby) {
            var next = connected(level, p);
            if (!next.equals(p) && canInstall(level, next, p, true)) update(level, p, next);
        }
    }

    private static List<Placement> neighbors(Level level, Placement from, Direction local) {
        var pos = from.anchor().relative(local.getAxis() == Direction.Axis.Y ? local : UrbanParts.rotate(local, from.orientation()));
        if (!level.hasChunkAt(pos)) return List.of();
        return parts(level, pos).stream().filter(p -> p.anchor().equals(pos)).toList();
    }

    private static String style(UrbanParts.Rule rule, String variant) {
        if (rule.styles() == null) return "";
        for (String key : rule.styles()) if (variant.equals(key) || variant.startsWith(key + '_')) return key;
        return null;
    }

    private static boolean compatibleStyle(UrbanParts.Rule rule, String a, String b) {
        if (a == null || b == null) return false;
        if (a.equals(b)) return true;
        return rule.type().equals("stairs") && flatStair(a) && flatStair(b);
    }

    private static boolean flatStair(String style) {
        return style.equals("platform") || style.equals("platform_access") || style.equals("landing_end");
    }

    private static boolean matches(Level level, Placement part, Direction local, boolean aligned) {
        var family = part.model().family();
        var rule = UrbanParts.family(family).auto();
        String style = style(rule, part.model().variant());
        for (var n : neighbors(level, part, local)) {
            var id = n.model().family();
            double expected = part.elevation() + local.getStepY();
            if (Math.abs(n.elevation() - expected) > .0001) continue;
            if (family.startsWith("yard_wall_") && id.equals("yard_wall_gate_pier") && n.model().variant().equals(style)) return true;
            if (id.equals(family) && compatibleStyle(rule, style, style(rule, n.model().variant()))
                    && (!aligned || n.orientation() == part.orientation())) return true;
        }
        return false;
    }

    private static Placement connected(Level level, Placement part) {
        if (part.orientation() < 0) return part;
        var model = part.model();
        var rule = UrbanParts.family(model.family()).auto();
        if (rule == null || rule.manual() != null && rule.manual().contains(model.variant())) return part;
        if (rule.extras() != null && rule.extras().stream().anyMatch(key -> model.variant().endsWith('_' + key))) return part;
        String style = style(rule, model.variant());
        if (style == null) return part;
        int mask = 0;
        String next = model.variant();
        switch (rule.type()) {
            case "mask", "roof" -> {
                for (int i = 0; i < AROUND.length; i++) if (matches(level, part, AROUND[i], false)) mask |= 1 << i;
                next = style + '_' + mask;
            }
            case "sheet" -> {
                Direction[] sides = {Direction.UP, Direction.EAST, Direction.DOWN, Direction.WEST};
                for (int i = 0; i < sides.length; i++) if (matches(level, part, sides[i], true)) mask |= 1 << i;
                next = mask == 0 ? style : style + '_' + mask;
            }
            case "vertical" -> next = rule.states().get((matches(level, part, Direction.DOWN, true) ? 1 : 0)
                    | (matches(level, part, Direction.UP, true) ? 2 : 0));
            case "line" -> next = rule.states().get((matches(level, part, Direction.WEST, true) ? 2 : 0)
                    | (matches(level, part, Direction.EAST, true) ? 1 : 0));
            case "strip", "stairs", "balcony", "window" -> {
                boolean west = matches(level, part, Direction.WEST, true);
                boolean east = matches(level, part, Direction.EAST, true);
                String middle = rule.type().equals("balcony") ? "straight" : rule.type().equals("window") ? "middle" : "mid";
                String solitary = rule.type().equals("window") ? "single" : "solo";
                String shape = west && east ? middle : west ? "right" : east ? "left" : solitary;
                if (rule.type().equals("balcony") && !(west && east)) {
                    for (Direction side : List.of(Direction.WEST, Direction.EAST)) {
                        if (matches(level, part, side, true)) continue;
                        var neighbor = neighbors(level, part, side).stream().filter(p -> p.model().family().equals(model.family())
                                && style.equals(style(rule, p.model().variant())) && p.orientation() >= 0
                                && (p.orientation() - part.orientation() & 1) == 1
                                && Math.abs(p.elevation() - part.elevation()) < .0001).findFirst();
                        if (neighbor.isPresent()) {
                            Direction facing = UrbanParts.rotate(Direction.NORTH, neighbor.get().orientation());
                            shape = facing == UrbanParts.rotate(side, part.orientation()) ? "outer" : "inner";
                            break;
                        }
                    }
                }
                next = style + '_' + shape;
                if (rule.type().equals("window") && model.variant().matches(".*_[12]$")) {
                    String art = next + model.variant().substring(model.variant().length() - 2);
                    if (UrbanParts.recipe(model.family() + '/' + art) != null) next = art;
                }
            }
            default -> { return part; }
        }
        if (next.equals(model.variant())) return part;
        var converted = part.change(next);
        return converted.model() == null ? part : converted;
    }

    static String next(Placement p, boolean shift) {
        var recipe = p.model();
        var f = UrbanParts.family(recipe.family());
        if (f.nativeStates() != null || !shift && f.cycle() == null) return null;
        String variant = recipe.variant();
        List<String> states = f.variants();
        if (!shift) {
            if (variant.endsWith("_open") || variant.endsWith("_closed")) {
                String next = variant.endsWith("_open") ? variant.replaceFirst("_open$", "_closed") : variant.replaceFirst("_closed$", "_open");
                if (states.contains(next)) return next;
            }
            if (variant.equals("closed") && states.contains("open")) return "open";
            if (variant.equals("open") && states.contains("closed")) return "closed";
        }
        if (states.size() < 2) return null;
        if (shift && f.auto() != null && f.auto().styles() != null && f.auto().styles().size() > 1) {
            String before = style(f.auto(), variant);
            if (before != null) {
                var styles = f.auto().styles();
                String after = styles.get((styles.indexOf(before) + 1) % styles.size());
                String newVariant = after + variant.substring(before.length());
                if (states.contains(newVariant)) return newVariant;
            }
        }
        return states.get((states.indexOf(variant) + 1) % states.size());
    }
}

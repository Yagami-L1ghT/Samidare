package com.l1ght.samidare.registry;

import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.ParkAccessRailBlock;
import com.l1ght.samidare.block.ParkRampBlock;
import com.l1ght.samidare.block.ParkShrubPlanterBlock;
import com.l1ght.samidare.block.Shape;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;

public final class ParkEntrance {
    public static final String STEPS = "park_entrance_steps";
    public static final String LOW = "park_access_ramp_low";
    public static final String MIDDLE = "park_access_ramp_middle";
    public static final String HIGH = "park_access_ramp_high";
    public static final String RAIL = "park_access_ramp_handrail";
    public static final String PLANTER = "park_shrub_planter";
    private static final String TAB = "parks_sports";
    private static final double THIRD = 16.0 / 3.0;
    private static final List<String> RAMPS = List.of(LOW, MIDDLE, HIGH);
    private static final List<List<String>> TEXT = List.of(
            List.of(STEPS, "公园入口台阶", "公園入口の石段", "Park entrance steps"),
            List.of(LOW, "无障碍坡道低段", "バリアフリー坂路・下段", "Accessible ramp, lower segment"),
            List.of(MIDDLE, "无障碍坡道中段", "バリアフリー坂路・中段", "Accessible ramp, middle segment"),
            List.of(HIGH, "无障碍坡道高段", "バリアフリー坂路・上段", "Accessible ramp, upper segment"),
            List.of(RAIL, "无障碍坡道双层扶手", "バリアフリー坂路の二段手すり", "Double accessible ramp handrail"),
            List.of(PLANTER, "连铺灌木花坛", "連結式生垣プランター", "Connecting hedge planter")
    );

    public static final DeferredBlock<ParkAccessRailBlock> HANDRAIL = SamidareContent.registerBlock(RAIL,
            () -> new ParkAccessRailBlock(properties().dynamicShape().sound(SoundType.METAL)), TAB);

    static void register() {
        SamidareContent.registerBlock(STEPS, () -> new FacingBlock(properties(),
                Shape.b(0, 0, 0, 16, THIRD, THIRD),
                Shape.b(0, 0, THIRD, 16, THIRD * 2, THIRD * 2),
                Shape.b(0, 0, THIRD * 2, 16, 16, 16)), TAB);
        for (int index = 0; index < RAMPS.size(); index++) {
            int rise = index;
            SamidareContent.registerBlock(RAMPS.get(index), () -> new ParkRampBlock(properties(), rise), TAB);
        }
        SamidareContent.registerBlock(PLANTER, () -> new ParkShrubPlanterBlock(properties()), TAB);
    }

    public static void translations(int language, BiConsumer<String, String> add) {
        for (List<String> entry : TEXT) add.accept("block.samidare." + entry.getFirst(), entry.get(language + 1));
        add.accept("tooltip.samidare.park_access_handrail", switch (language) {
            case 0 -> "对准坡道或平台的边缘放置。空手潜行右键：平地扶手换边，坡道上的扶手取下。";
            case 1 -> "坂路や踊り場の端を狙って設置。素手でスニーク右クリック：平地の手すりは位置を変更、坂路では取外し。";
            default -> "Aim at the edge of the ramp or landing. Sneak-use with an empty hand to move a flat rail to the other lane or remove a ramp rail.";
        });
    }

    private static BlockBehaviour.Properties properties() {
        return com.l1ght.samidare.port.RegistryKeys.block().noOcclusion().isViewBlocking((state, level, pos) -> false)
                .strength(1.5f, 6).mapColor(MapColor.STONE).sound(SoundType.STONE);
    }

    private ParkEntrance() {}
}

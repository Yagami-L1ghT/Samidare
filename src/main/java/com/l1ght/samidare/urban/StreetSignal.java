package com.l1ght.samidare.urban;

import com.l1ght.samidare.block.RoadSignalBlock;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;

final class StreetSignal {
    private static final String VEHICLE = "junction_signal_head_";
    private static final String PEDESTRIAN = "junction_pedestrian_head_";
    private static final EnumProperty<Lamp> VEHICLE_LAMP = EnumProperty.create("lamp", Lamp.class);
    private static final EnumProperty<Lamp> PEDESTRIAN_LAMP = EnumProperty.create("lamp", Lamp.class, Lamp.RED, Lamp.GREEN);

    enum Lamp implements StringRepresentable {
        RED("red", "stop"),
        YELLOW("yellow", "caution"),
        GREEN("green", "go");

        private final String name;
        private final String form;

        Lamp(String name, String form) {
            this.name = name;
            this.form = form;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    static EnumProperty<Lamp> property(String id) {
        if (id.startsWith(VEHICLE)) return VEHICLE_LAMP;
        if (id.startsWith(PEDESTRIAN)) return PEDESTRIAN_LAMP;
        return null;
    }

    static Property<?>[] properties(Property<?> part, EnumProperty<Lamp> lamp) {
        if (part == null) return lamp == null ? new Property<?>[0] : new Property<?>[]{lamp, RoadSignalBlock.WIRED};
        return lamp == null ? new Property<?>[]{part} : new Property<?>[]{part, lamp, RoadSignalBlock.WIRED};
    }

    static Lamp defaultLamp(String form) {
        return switch (form) {
            case "go" -> Lamp.GREEN;
            case "caution" -> Lamp.YELLOW;
            default -> Lamp.RED;
        };
    }

    static int mesh(EnumProperty<Lamp> property, Lamp lamp, int member) {
        String prefix = property == PEDESTRIAN_LAMP ? PEDESTRIAN : VEHICLE;
        return StreetKit.blocks().get(prefix + lamp.form).forms().getFirst().cells().get(member).mesh();
    }

    static Lamp lamp(EnumProperty<Lamp> property, int tick) {
        if (property == PEDESTRIAN_LAMP) {
            return tick < RoadSignalBlock.PEDESTRIAN_STEADY_END ? Lamp.GREEN : Lamp.RED;
        }
        if (tick < RoadSignalBlock.VEHICLE_GREEN_END) return Lamp.GREEN;
        return tick < RoadSignalBlock.VEHICLE_YELLOW_END ? Lamp.YELLOW : Lamp.RED;
    }

    static int untilChange(EnumProperty<Lamp> property, int tick) {
        if (property == PEDESTRIAN_LAMP && tick < RoadSignalBlock.PEDESTRIAN_STEADY_END) {
            return RoadSignalBlock.PEDESTRIAN_STEADY_END - tick;
        }
        if (property == VEHICLE_LAMP) {
            if (tick < RoadSignalBlock.VEHICLE_GREEN_END) return RoadSignalBlock.VEHICLE_GREEN_END - tick;
            if (tick < RoadSignalBlock.VEHICLE_YELLOW_END) return RoadSignalBlock.VEHICLE_YELLOW_END - tick;
        }
        return RoadSignalBlock.PERIOD - tick;
    }

    private StreetSignal() {}
}

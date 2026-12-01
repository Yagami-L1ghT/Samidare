package com.l1ght.samidare.block;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public final class Props {
    public interface Named extends StringRepresentable {
        String name();

        @Override
        default String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Conn implements Named {
        SINGLE, LEFT, MIDDLE, RIGHT, OUTER, INNER, OUTER_FLIP, INNER_FLIP;

        public static Conn of(boolean e, boolean w) {
            return e && w ? MIDDLE : w ? LEFT : e ? RIGHT : SINGLE;
        }

        public boolean linear() {
            return ordinal() < 4;
        }

        public boolean flip() {
            return this == OUTER_FLIP || this == INNER_FLIP;
        }

        public boolean outer() {
            return this == OUTER || this == OUTER_FLIP;
        }
    }

    public enum Offset implements Named {
        CENTER, LEFT, RIGHT;

        public Offset next() {
            return values()[(ordinal() + 1) % 3];
        }
    }

    public enum Goods implements Named { DRINKS, SNACKS, CANNED, MILK, DAILY, CANDY, TOOLS }

    public enum Paint implements Named { RED, TEAL, BLUE, WHITE, GREY }

    public enum AeroColor implements Named {
        BLUE, LIME, MINT, LAVENDER, CORAL, PEARL;

        public String suffix(AeroColor defaultColor) {
            return this == defaultColor ? "" : "_" + getSerializedName();
        }
    }

    public enum Swing implements Named { CLOSED, OPEN_IN, OPEN_OUT }

    public enum Hang implements Named {
        CENTER, OUTER, WALL;

        public Hang next() {
            return values()[(ordinal() + 1) % 3];
        }
    }

    public static final EnumProperty<Conn> CONN4 = EnumProperty.create("shape", Conn.class, Conn.SINGLE, Conn.LEFT, Conn.MIDDLE, Conn.RIGHT);
    public static final EnumProperty<Conn> CONN6 = EnumProperty.create("shape", Conn.class);
    public static final EnumProperty<Offset> OFFSET = EnumProperty.create("offset", Offset.class);
    public static final EnumProperty<Goods> GOODS = EnumProperty.create("goods", Goods.class);
    public static final EnumProperty<Paint> COLOR = EnumProperty.create("color", Paint.class);
    public static final EnumProperty<AeroColor> AERO_COLOR = EnumProperty.create("color", AeroColor.class);
    public static final EnumProperty<Swing> SWING = EnumProperty.create("swing", Swing.class);
    public static final EnumProperty<Hang> HANG = EnumProperty.create("hang", Hang.class);
    public static final IntegerProperty COL = IntegerProperty.create("col", 0, 2);
    public static final IntegerProperty ROW = IntegerProperty.create("row", 0, 2);
    public static final IntegerProperty COL2 = IntegerProperty.create("col", 0, 1);
    public static final IntegerProperty ROW2 = IntegerProperty.create("row", 0, 1);
    public static final IntegerProperty COL4 = IntegerProperty.create("col", 0, 3);
    public static final BooleanProperty SILL = BooleanProperty.create("sill");
    public static final BooleanProperty HEAD = BooleanProperty.create("head");
    public static final BooleanProperty UP = BooleanProperty.create("up");
    public static final BooleanProperty DOWN = BooleanProperty.create("down");
    public static final BooleanProperty LEFT = BooleanProperty.create("left");
    public static final BooleanProperty RIGHT = BooleanProperty.create("right");
    public static final BooleanProperty BARE = BooleanProperty.create("bare");
    public static final BooleanProperty CLEAR = BooleanProperty.create("clear");

    private Props() {
    }
}

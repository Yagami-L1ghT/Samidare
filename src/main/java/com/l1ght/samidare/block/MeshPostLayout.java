package com.l1ght.samidare.block;

import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;

import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;

/** Only a post's physical sockets can store a connection, relative to its front. */
public enum MeshPostLayout {
    END(Port.RIGHT), CORNER(Port.RIGHT, Port.BACK), TEE(Port.RIGHT, Port.LEFT, Port.FRONT), STRAIGHT(Port.RIGHT, Port.LEFT);

    public enum Port {
        RIGHT("right_link"), LEFT("left_link"), FRONT("front_link"), BACK("back_link");

        private final BooleanProperty property;

        Port(String name) { property = BooleanProperty.create(name); }

        public BooleanProperty property() { return property; }

        public Direction side(Direction front) {
            return switch (this) {
                case RIGHT -> front.getClockWise();
                case LEFT -> front.getCounterClockWise();
                case FRONT -> front;
                case BACK -> front.getOpposite();
            };
        }
    }

    private final List<Port> ports;

    MeshPostLayout(Port... ports) { this.ports = List.of(ports); }

    public static MeshPostLayout forId(String id) {
        if (!id.startsWith("green_mesh_") && !id.startsWith("ball_net_")) return null;
        if (id.endsWith("_end_post")) return END;
        if (id.endsWith("_corner_post")) return CORNER;
        if (id.endsWith("_tee_post")) return TEE;
        if (id.endsWith("_gate_post") || id.equals("green_mesh_post")) return STRAIGHT;
        return null;
    }

    public List<Port> ports() { return ports; }

    Property<?>[] properties() { return ports.stream().map(Port::property).toArray(Property<?>[]::new); }

    private Port port(BlockState state, Direction side) {
        Direction front = state.getValue(FACING);
        for (Port port : ports) if (port.side(front) == side) return port;
        return null;
    }

    public boolean hasPort(BlockState state, Direction side) { return port(state, side) != null; }

    public boolean connected(BlockState state, Direction side) {
        var port = port(state, side);
        return port != null && state.getValue(port.property());
    }

    BlockState set(BlockState state, Direction side, boolean connected) {
        var port = port(state, side);
        return port == null ? state : state.setValue(port.property(), connected);
    }

    BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) return state;
        Direction mirrored = mirror.mirror(state.getValue(FACING));
        // A mirror changes a right-facing socket into a left-facing socket. Reorient
        // these two asymmetric housings so the mirrored links still fit their sockets.
        Direction front = switch (this) {
            case END -> mirrored.getOpposite();
            case CORNER -> mirrored.getClockWise();
            case TEE, STRAIGHT -> mirrored;
        };
        BlockState result = state.setValue(FACING, front);
        for (Port port : ports) {
            result = result.setValue(port.property(), connected(state, mirror.mirror(port.side(front))));
        }
        return result;
    }
}

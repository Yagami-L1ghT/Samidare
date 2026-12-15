package com.l1ght.samidare.client.terminal;

import com.l1ght.samidare.client.model.*;
import com.l1ght.samidare.block.AeroBarBlock;
import com.l1ght.samidare.block.AeroJellyGlassBlock;
import com.l1ght.samidare.block.Conn;
import com.l1ght.samidare.block.ConnBlock;
import com.l1ght.samidare.block.ConnectedPanelBlock;
import com.l1ght.samidare.block.CrossingBlock;
import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.MeshTransitionPostBlock;
import com.l1ght.samidare.block.OfficeDeskBlock;
import com.l1ght.samidare.block.Props;
import com.l1ght.samidare.shrine.EmaWallBlockEntity;
import com.l1ght.samidare.shrine.ShrineRitualBlock;
import com.l1ght.samidare.terminal.BuildExamples;
import com.l1ght.samidare.urban.StreetBlock;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/** An isolated render scene made from the same models and blockstates as the playable world. */
final class TerminalPreview {
    record Area(int x, int y, int width, int height) {
        boolean contains(float px, float py) {
            return px >= x && py >= y && px < x + width && py < y + height;
        }
    }
    private static final class Scene implements BlockAndTintGetter {
        private final Map<BlockPos, BlockState> states;
        private final Map<BlockPos, BlockEntity> entities;
        private final net.minecraft.world.level.biome.Biome tint;

        Scene(Map<BlockPos, BlockState> states) {
            this(states, Map.of());
        }

        Scene(Map<BlockPos, BlockState> states, Map<BlockPos, BlockEntity> entities) {
            this.states = states;
            this.entities = entities;
            var mc = Minecraft.getInstance();
            this.tint = mc.level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME)
                    .getHolderOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS).value();
        }

        @Override public BlockEntity getBlockEntity(BlockPos pos) { return entities.get(pos); }
        @Override public BlockState getBlockState(BlockPos pos) { return states.getOrDefault(pos, Blocks.AIR.defaultBlockState()); }
        @Override public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
        @Override public int getHeight() { return 384; }
        @Override public int getMinBuildHeight() { return -64; }
        @Override public LevelLightEngine getLightEngine() { return Minecraft.getInstance().level.getLightEngine(); }
        @Override public int getBrightness(LightLayer light, BlockPos pos) {
            return light == LightLayer.SKY ? 15 : getBlockState(pos).getLightEmission();
        }
        @Override public int getRawBrightness(BlockPos pos, int darken) { return 15 - darken; }
        @Override public float getShade(Direction face, boolean shade) {
            if (!shade) return 1;
            return switch (face) {
                case DOWN -> .67f;
                case UP -> 1;
                case NORTH, SOUTH -> .88f;
                case EAST, WEST -> .79f;
            };
        }
        @Override public int getBlockTint(BlockPos pos, ColorResolver resolver) {
            return resolver.getColor(tint, pos.getX(), pos.getZ());
        }
    }

    private static final Vector3f KEY_LIGHT = new Vector3f(-.4f, -.83f, .49f).normalize();
    private static final Vector3f FILL_LIGHT = new Vector3f(.7f, -.16f, .66f).normalize();
    private record ExampleScene(BuildExamples.Example example, int stage, Direction direction, Scene scene, AABB focus,
                                BuildExamples.Attachment attachment, GuideFace face) {}
    private ExampleScene exampleScene;
    private BakedModel framedModel;
    private BlockState framedState;
    private ItemFrame itemFrame;

    private record ItemFrame(float x, float y, float z, float span) {
        static ItemFrame fit(BakedModel model, BlockState state, ItemStack stack) {
            var min = new Vector3f(Float.POSITIVE_INFINITY);
            var max = new Vector3f(Float.NEGATIVE_INFINITY);
            var point = new Vector3f();
            var random = RandomSource.create();
            var sides = Direction.values();
            for (var pass : List.of(model)) {
                for (int side = 0; side <= sides.length; side++) {
                    random.setSeed(42);
                    for (var quad : LayeredModel.quads(pass, state, side == sides.length ? null : sides[side], random, ModelData.EMPTY, null)) {
                        var vertices = quad.getVertices();
                        for (int i = 0; i < vertices.length; i += vertices.length / 4) {
                            point.set(Float.intBitsToFloat(vertices[i]), Float.intBitsToFloat(vertices[i + 1]),
                                    Float.intBitsToFloat(vertices[i + 2]));
                            min.min(point);
                            max.max(point);
                        }
                    }
                }
            }
            if (!Float.isFinite(min.x)) return new ItemFrame(.5f, .5f, .5f, 1.6f);
            return new ItemFrame((min.x + max.x) / 2, (min.y + max.y) / 2, (min.z + max.z) / 2,
                    Math.max(.85f, max.distance(min)));
        }
    }

    void item(GuiGraphics gui, Area a, int height, ItemStack stack, float yaw, float pitch, float zoom) {
        if (stack.isEmpty()) return;
        withViewport(gui, a, height, () -> {
            var mc = Minecraft.getInstance();
            var model = mc.getItemRenderer().getModel(stack, mc.level, mc.player, 0);
            var display = model.getTransforms().getTransform(ItemDisplayContext.GUI);
            BlockState state = null;
            if (stack.getItem() instanceof BlockItem item
                    && item.getBlock().defaultBlockState().isCollisionShapeFullBlock(mc.level, mc.player.blockPosition())
                    && !(item.getBlock() instanceof StreetBlock)) {
                state = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).apply(item.getBlock().defaultBlockState());
                model = mc.getBlockRenderer().getBlockModel(state);
            }
            if (model != framedModel || state != framedState) {
                itemFrame = ItemFrame.fit(model, state, stack);
                framedModel = model;
                framedState = state;
            }
            float scale = Math.min(a.width, a.height) * .87f * zoom / itemFrame.span;
            float offset = state == null ? .5f : 0;
            var pose = pose(a, scale, display.rotation.y() + yaw, pitch,
                    itemFrame.x - offset, itemFrame.y - offset, itemFrame.z - offset);
            if (state != null) {
                drawBlocks(new Scene(Map.of(BlockPos.ZERO, state)), pose, gui.bufferSource());
            } else {
                RenderSystem.setShaderLights(KEY_LIGHT, FILL_LIGHT);
                mc.getItemRenderer().renderStatic(stack, ItemDisplayContext.NONE, LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, pose, gui.bufferSource(), mc.level, 0);
            }
            gui.bufferSource().endBatch();
        });
    }

    void example(GuiGraphics gui, Area a, int height, BuildExamples.Example example, int stage,
                 Direction direction, float yaw, float pitch, float zoom) {
        withViewport(gui, a, height, () -> {
            if (exampleScene == null || exampleScene.example != example || exampleScene.stage != stage || exampleScene.direction != direction) {
                exampleScene = makeExampleScene(example, stage, direction);
            }
            var bounds = exampleScene.focus;
            var center = bounds.getCenter();
            var turn = BuildExamples.rotation(direction);
            var mount = exampleScene.attachment;
            double margin = mount != null ? .48 : stage >= 0 && example.steps().get(stage).instruction().equals("tree_fit") ? .3 : 2;
            float horizontal = (float)Math.hypot(bounds.getXsize() + margin, bounds.getZsize() + margin);
            float vertical = (float)((bounds.getYsize() + 1) * Math.abs(Math.cos(Math.toRadians(pitch)))
                    + horizontal * Math.abs(Math.sin(Math.toRadians(pitch))));
            var front = mount != null && mount.face().getAxis().isHorizontal() ? mount.face() : turn.rotate(example.front());
            var pose = pose(a, Math.min(a.width / horizontal, a.height / vertical) * .93f * zoom,
                    yaw + front.toYRot(), pitch, (float)center.x, (float)center.y - (mount == null ? .4f : 0), (float)center.z);
            var scene = exampleScene.scene;
            drawBlocks(scene, pose, gui.bufferSource());
            gui.bufferSource().endBatch();
            for (var entity : scene.entities.values()) {
                if (entity instanceof EmaWallBlockEntity || entity instanceof CrossingBlock.Entity) {
                    drawEntity(entity, pose, gui.bufferSource());
                }
            }
            gui.bufferSource().endBatch();
            if (stage >= 0) outline(pose.last().pose(), example.steps().get(stage).target(BlockPos.ZERO, direction), exampleScene.face);
        });
    }

    private static ExampleScene makeExampleScene(BuildExamples.Example example, int stage, Direction direction) {
        var bounds = example.bounds(direction);
        var turn = BuildExamples.rotation(direction);
        var states = new LinkedHashMap<BlockPos, BlockState>();
        var entities = new LinkedHashMap<BlockPos, BlockEntity>();
        int floorY = (int)bounds.minY - 1;
        for (int x = (int)bounds.minX - 1; x < (int)bounds.maxX + 1; x++) {
            for (int z = (int)bounds.minZ - 1; z < (int)bounds.maxZ + 1; z++) {
                states.put(new BlockPos(x, floorY, z), Blocks.SMOOTH_STONE.defaultBlockState());
            }
        }
        var steps = example.steps();
        var mount = stage < 0 ? null : steps.get(stage).attachmentAt(BlockPos.ZERO, direction);
        // Keep the mounting surface visible instead of drawing the new flag or screen over it.
        int count = stage < 0 ? steps.size() : stage + (mount == null ? 1 : 0);
        for (int i = 0; i < count; i++) {
            var step = steps.get(i);
            for (var cell : step.cells()) {
                var pos = cell.at().rotate(turn);
                var state = cell.state().rotate(turn);
                states.put(pos, state);
                if (state.getBlock() instanceof CrossingBlock) entities.put(pos, new CrossingBlock.Entity(pos, state));
            }
            if (step.detail() != null) {
                var anchor = step.cells().getFirst().at().rotate(turn);
                entities.put(anchor, step.detail().preview(anchor, states.get(anchor)));
            }
        }
        var scene = new Scene(states, entities);
        states.replaceAll((pos, state) -> state.getBlock() instanceof MeshTransitionPostBlock ? state : connected(scene, pos, state));
        // The post samples the connected neighbors, including the single ball net's stacked profile.
        states.replaceAll((pos, state) -> state.getBlock() instanceof MeshTransitionPostBlock post ? post.connect(state, scene, pos) : state);
        GuideFace face = null;
        if (mount != null) {
            var target = steps.get(stage).target(BlockPos.ZERO, direction);
            bounds = new AABB(mount.support()).minmax(new AABB(target));
            face = GuideFace.on(mount, GuideFace.shape(scene, mount));
        } else if (stage >= 0 && steps.get(stage).instruction().equals("tree_fit")) {
            var root = steps.get(stage).target(BlockPos.ZERO, direction);
            bounds = new AABB(root).inflate(.45, 0, .45).expandTowards(0, .7, 0);
        }
        return new ExampleScene(example, stage, direction, scene, bounds, mount, face);
    }

    private static <T extends BlockEntity> void drawEntity(T entity, PoseStack pose, MultiBufferSource buffers) {
        var renderer = Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(entity);
        if (renderer == null) return;
        var pos = entity.getBlockPos();
        pose.pushPose();
        pose.translate(pos.getX(), pos.getY(), pos.getZ());
        renderer.render(entity, 0, pose, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    private static BlockState connected(Scene scene, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof StreetBlock street) return street.connect(state, scene, pos);
        if (state.getBlock() instanceof ConnectedPanelBlock panel) return panel.connect(state, scene, pos);
        if (state.getBlock() instanceof MeshTransitionPostBlock post) return post.connect(state, scene, pos);
        if (state.getBlock() instanceof ConnBlock block) return block.joinedState(state, scene, pos);
        if (state.getBlock() instanceof AeroBarBlock.Straight bar) return bar.connect(state, scene, pos);
        if (state.getBlock() instanceof OfficeDeskBlock || state.getBlock() instanceof ShrineRitualBlock.FortuneRack) {
            return state.setValue(Props.CONN4, Conn.line(scene, pos, state.getBlock(), state.getValue(FacingBlock.FACING)));
        }
        if (state.getBlock() instanceof IronBarsBlock) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side), scene.getBlockState(pos.relative(side)).is(state.getBlock()));
            }
        } else if (state.getBlock() instanceof AeroJellyGlassBlock) {
            var above = scene.getBlockState(pos.above());
            var below = scene.getBlockState(pos.below());
            var axis = state.getValue(FacingBlock.FACING).getAxis();
            state = state.setValue(AeroJellyGlassBlock.UP, above.is(state.getBlock()) && above.getValue(FacingBlock.FACING).getAxis() == axis)
                    .setValue(AeroJellyGlassBlock.DOWN, below.is(state.getBlock()) && below.getValue(FacingBlock.FACING).getAxis() == axis);
        }
        return state;
    }

    private static void drawBlocks(Scene scene, PoseStack pose, MultiBufferSource buffers) {
        var random = RandomSource.create();
        for (var entry : scene.states.entrySet()) {
            drawBlock(scene, pose, buffers, random, entry.getKey(), entry.getValue());
        }
    }

    private static void drawBlock(Scene scene, PoseStack pose, MultiBufferSource buffers, RandomSource random,
                                  BlockPos pos, BlockState state) {
        if (state.getRenderShape() != net.minecraft.world.level.block.RenderShape.MODEL) return;
        var dispatcher = Minecraft.getInstance().getBlockRenderer();
        var model = dispatcher.getBlockModel(state);
        var modelData = LayeredModel.data(model, scene, pos, state, state.getBlock() instanceof com.l1ght.samidare.urban.StreetBlock
                            ? com.l1ght.samidare.client.sra.StreetDetail.PREVIEW : ModelData.EMPTY);
        pose.pushPose();
        pose.translate(pos.getX(), pos.getY(), pos.getZ());
        random.setSeed(state.getSeed(pos));
        for (RenderType layer : LayeredModel.layers(model, state, random, modelData)) {
            var type = layer == RenderType.translucent() ? RenderType.translucentMovingBlock() : layer;
            dispatcher.getModelRenderer().tesselateBlock(scene, LayeredModel.pass(model, modelData, layer), state, pos,
                    pose, buffers.getBuffer(type), true, random, state.getSeed(pos), net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
        }
        pose.popPose();
    }

    private static PoseStack pose(Area a, float scale, float yaw, float pitch, float cx, float cy, float cz) {
        var pose = new PoseStack();
        pose.translate(a.x + a.width * .5f, a.y + a.height * .51f, 400);
        pose.scale(scale, -scale, scale);
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.translate(-cx, -cy, -cz);
        return pose;
    }

    private static void withViewport(GuiGraphics gui, Area area, int height, Runnable render) {
        gui.flush();
        int density = TerminalGraphics.RASTER_SCALE;
        RenderSystem.enableScissor(area.x * density, (height - area.y - area.height) * density, area.width * density, area.height * density);
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.enableDepthTest();
        Lighting.setupFor3DItems();
        try { render.run(); }
        finally {
            RenderSystem.disableScissor();
            Lighting.setupFor3DItems();
        }
    }

    private static void outline(Matrix4f pose, BlockPos at, GuideFace face) {
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        var line = Tesselator.getInstance().begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
        float x = at.getX() - .015f, y = at.getY() + .012f, z = at.getZ() - .015f;
        int ink = 0xffae3c27;
        for (int dy = 0; dy <= 1; dy++) {
            line.addVertex(pose, x, y + dy, z).setColor(ink);
            line.addVertex(pose, x + 1.03f, y + dy, z).setColor(ink);
            line.addVertex(pose, x, y + dy, z).setColor(ink);
            line.addVertex(pose, x, y + dy, z + 1.03f).setColor(ink);
            line.addVertex(pose, x + 1.03f, y + dy, z).setColor(ink);
            line.addVertex(pose, x + 1.03f, y + dy, z + 1.03f).setColor(ink);
            line.addVertex(pose, x, y + dy, z + 1.03f).setColor(ink);
            line.addVertex(pose, x + 1.03f, y + dy, z + 1.03f).setColor(ink);
        }
        BufferUploader.drawWithShader(line.buildOrThrow());
        if (face != null) attachmentOutline(pose, face);
        RenderSystem.enableDepthTest();
    }

    private static void attachmentOutline(Matrix4f pose, GuideFace face) {
        var ink = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        // Work in terminal pixels so the mark remains legible at all zoom levels and render scales.
        for (int pass = 0; pass < 2; pass++) {
            int color = pass == 0 ? 0xfffff2d5 : GuideFace.INK;
            float width = pass == 0 ? 3.6f : 1.9f;
            for (var edge : face.segments()) {
                var a = pose.transformPosition(new Vector3f((float)edge.a().x, (float)edge.a().y, (float)edge.a().z));
                var b = pose.transformPosition(new Vector3f((float)edge.b().x, (float)edge.b().y, (float)edge.b().z));
                float dx = b.x - a.x, dy = b.y - a.y;
                float length = (float)Math.hypot(dx, dy);
                if (length < .02f) continue;
                float x = -dy * width * .5f / length, y = dx * width * .5f / length;
                ink.addVertex(a.x - x, a.y - y, a.z).setColor(color);
                ink.addVertex(a.x + x, a.y + y, a.z).setColor(color);
                ink.addVertex(b.x + x, b.y + y, b.z).setColor(color);
                ink.addVertex(b.x - x, b.y - y, b.z).setColor(color);
            }
        }
        var mesh = ink.build();
        if (mesh != null) BufferUploader.drawWithShader(mesh);
    }
}

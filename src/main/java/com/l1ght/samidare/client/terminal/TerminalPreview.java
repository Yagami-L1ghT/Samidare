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
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.l1ght.samidare.client.model.SceneModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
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
            this.tint = mc.level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME)
                    .getOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS).value();
        }

        @Override public BlockEntity getBlockEntity(BlockPos pos) { return entities.get(pos); }
        @Override public BlockState getBlockState(BlockPos pos) { return states.getOrDefault(pos, Blocks.AIR.defaultBlockState()); }
        @Override public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
        @Override public int getHeight() { return 384; }
        @Override public int getMinY() { return -64; }
        @Override public LevelLightEngine getLightEngine() { return Minecraft.getInstance().level.getLightEngine(); }
        @Override public int getBrightness(LightLayer light, BlockPos pos) {
            return light == LightLayer.SKY ? 15 : getBlockState(pos).getLightEmission();
        }
        @Override public int getRawBrightness(BlockPos pos, int darken) { return 15 - darken; }
        @Override public net.minecraft.world.level.CardinalLighting cardinalLighting() {
            return new net.minecraft.world.level.CardinalLighting(.67f, 1f, .88f, .88f, .79f, .79f);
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
    private record ItemFrame(float x, float y, float z, float span) {
        static ItemFrame fit(SceneModel model, BlockState state, net.minecraft.client.renderer.item.ItemStackRenderState item) {
            var min = new Vector3f(Float.POSITIVE_INFINITY);
            var max = new Vector3f(Float.NEGATIVE_INFINITY);
            if (state==null) {
                item.visitExtents(point -> { min.min(point); max.max(point); });
            } else {
                var random=RandomSource.create(42);
                var scene=new Scene(Map.of(BlockPos.ZERO,state));
                var data=LayeredModel.data(model,scene,BlockPos.ZERO,state,ModelData.EMPTY);
                for (var layer:LayeredModel.layers(model,state,random,data)) {
                    for(int side=0;side<=6;side++) {
                        random.setSeed(state.getSeed(BlockPos.ZERO));
                        for(var face:LayeredModel.quads(model,state,side==6?null:Direction.from3DDataValue(side),random,data,layer)) {
                            var vertices=face.getVertices();
                            for(int i=0;i<vertices.length;i+=vertices.length/4){
                                var p=new Vector3f(Float.intBitsToFloat(vertices[i]),Float.intBitsToFloat(vertices[i+1]),Float.intBitsToFloat(vertices[i+2]));
                                min.min(p);max.max(p);
                            }
                        }
                    }
                }
            }
            if(!Float.isFinite(min.x)){float c=state==null?0:.5f;return new ItemFrame(c,c,c,1.6f);}
            return new ItemFrame((min.x+max.x)/2,(min.y+max.y)/2,(min.z+max.z)/2,Math.max(.85f,max.distance(min)));
        }
    }

    void item(GuiGraphicsExtractor gui, Area a, int height, ItemStack stack, float yaw, float pitch, float zoom) {
        if (stack.isEmpty()) return;
        withViewport(gui, a, height, pass -> {
            var mc = Minecraft.getInstance();
            var items=mc.getItemModelResolver();
            var actual=new net.minecraft.client.renderer.item.ItemStackRenderState();
            items.updateForTopItem(actual,stack,ItemDisplayContext.GUI,mc.level,mc.player,0);
            float rotation=actual.isEmpty()?0:actual.firstLayer().itemTransform.rotation().y();
            items.updateForTopItem(actual,stack,ItemDisplayContext.NONE,mc.level,mc.player,0);
            SceneModel model=null;
            BlockState state = null;
            if (stack.getItem() instanceof BlockItem item
                    && item.getBlock().defaultBlockState().isCollisionShapeFullBlock(mc.level, mc.player.blockPosition())
                    && !(item.getBlock() instanceof StreetBlock)) {
                state = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).apply(item.getBlock().defaultBlockState());
                model = com.l1ght.samidare.client.model.SceneBake261.block(state);
            }
            var fit = ItemFrame.fit(model, state, actual);
            float scale = Math.min(a.width, a.height) * .87f * zoom / fit.span;
            var pose = pose(a, scale, rotation + yaw, pitch, fit.x,fit.y,fit.z);
            if (state != null) drawBlocks(new Scene(Map.of(BlockPos.ZERO,state)),pose,pass.mesh);
            else actual.submit(pose,pass.nodes,LightCoordsUtil.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,0);
        });
    }

    void example(GuiGraphicsExtractor gui, Area a, int height, BuildExamples.Example example, int stage,
                 Direction direction, float yaw, float pitch, float zoom) {
        withViewport(gui, a, height, pass -> {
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
            drawBlocks(scene, pose, pass.mesh);
            for (var entity : scene.entities.values()) {
                if (entity instanceof EmaWallBlockEntity || entity instanceof CrossingBlock.Entity) {
                    drawEntity(entity, pose, pass.mesh);
                }
            }
            if (stage >= 0) outline(gui, a, pose.last().pose(), example.steps().get(stage).target(BlockPos.ZERO, direction), exampleScene.face);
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
        Object renderer = Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(entity);
        if (renderer == null) return;
        var pos = entity.getBlockPos();
        pose.pushPose();
        pose.translate(pos.getX(), pos.getY(), pos.getZ());
        if (!(renderer instanceof com.l1ght.samidare.client.Renderer261<?> local))
            throw new IllegalStateException("Unexpected example renderer: " + renderer.getClass());
        @SuppressWarnings("unchecked") var exampleRenderer = (com.l1ght.samidare.client.Renderer261<T>) local;
        exampleRenderer.render(entity, 0, pose, buffers, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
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
        var model = com.l1ght.samidare.client.model.SceneBake261.block(state);
        var data = LayeredModel.data(model,scene,pos,state,state.getBlock() instanceof StreetBlock
                ? com.l1ght.samidare.client.sra.StreetDetail.PREVIEW : ModelData.EMPTY);
        var colors = Minecraft.getInstance().getBlockColors();
        pose.pushPose();
        pose.translate(pos.getX(),pos.getY(),pos.getZ());
        long seed=state.getSeed(pos);
        random.setSeed(seed);
        for (var layer : LayeredModel.layers(model,state,random,data)) {
            var sink=buffers.getBuffer(com.l1ght.samidare.client.model.RenderTypeHelper.getEntityRenderType(layer,false));
            for(int i=0;i<=6;i++) {
                var side=i==6?null:Direction.from3DDataValue(i);
                if(side!=null && !net.minecraft.world.level.block.Block.shouldRenderFace(state,scene.getBlockState(pos.relative(side)),side))continue;
                random.setSeed(seed);
                for(var face:LayeredModel.quads(model,state,side,random,data,layer)) {
                    int tint=-1;
                    if(face.isTinted()) {
                        if(com.l1ght.samidare.client.ShinkansenLighting.enabled(state.getBlock()))
                            tint=com.l1ght.samidare.client.ShinkansenLighting.shade(state,scene,face.getTintIndex());
                        else {
                            var source=colors.getTintSource(state,face.getTintIndex());
                            if(source!=null)tint=source.colorInWorld(state,scene,pos);
                        }
                    }
                    float shade=face.isShade()?scene.cardinalLighting().byFace(face.getDirection()):1;
                    com.l1ght.samidare.client.model.Mesh261.quad(pose.last(),sink,face,shade*((tint>>16)&255)/255f,
                            shade*((tint>>8)&255)/255f,shade*(tint&255)/255f,1,LightCoordsUtil.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
                }
            }
        }
        pose.popPose();
    }

    private static PoseStack pose(Area a, float scale, float yaw, float pitch, float cx, float cy, float cz) {
        var pose = new PoseStack();
        pose.translate(a.width * .5f, a.height * .51f, 400);
        pose.scale(scale, -scale, scale);
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.translate(-cx, -cy, -cz);
        return pose;
    }

    private static void withViewport(GuiGraphicsExtractor gui, Area area, int height,
                                     java.util.function.Consumer<TerminalSurface.Layer> render) {
        gui.nextStratum();
        gui.enableScissor(area.x, area.y, area.x + area.width, area.y + area.height);
        try { render.accept(TerminalSurface.preview(gui, area.x, area.y, area.width, area.height)); }
        finally { gui.disableScissor(); }
    }

    private static void edge(com.mojang.blaze3d.vertex.VertexConsumer out, Matrix4f pose,
                             float x, float y, float z, float dx, float dz, int color) {
        var a = pose.transformPosition(new Vector3f(x,y,z));
        var b = pose.transformPosition(new Vector3f(x+dx,y,z+dz));
        float sx = b.x-a.x, sy = b.y-a.y, length = (float)Math.hypot(sx,sy);
        if (length < .02f) return;
        float u = -.5f*sy/length, v = .5f*sx/length;
        out.addVertex(a.x-u,a.y-v,0).setColor(color);
        out.addVertex(a.x+u,a.y+v,0).setColor(color);
        out.addVertex(b.x+u,b.y+v,0).setColor(color);
        out.addVertex(b.x-u,b.y-v,0).setColor(color);
    }

    private static void outline(GuiGraphicsExtractor gui, Area area, Matrix4f model, BlockPos at, GuideFace face) {
        var pose = new Matrix4f().translate(area.x, area.y, 0).mul(model);
        gui.nextStratum();
        com.l1ght.samidare.client.Draw261.gui(gui,(unused,buffers) -> {
            var line = buffers.getBuffer(net.minecraft.client.renderer.rendertype.RenderTypes.debugQuads());
            float x = at.getX() - .015f, y = at.getY() + .012f, z = at.getZ() - .015f;
            int ink = 0xffae3c27;
            for (int dy = 0; dy <= 1; dy++) {
                edge(line,pose,x,y+dy,z,1.03f,0,ink);
                edge(line,pose,x,y+dy,z,0,1.03f,ink);
                edge(line,pose,x+1.03f,y+dy,z,0,1.03f,ink);
                edge(line,pose,x,y+dy,z+1.03f,1.03f,0,ink);
            }
            if (face != null) attachmentOutline(pose, face, line);
        });
    }

    private static void attachmentOutline(Matrix4f pose, GuideFace face, com.mojang.blaze3d.vertex.VertexConsumer ink) {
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
    }
}

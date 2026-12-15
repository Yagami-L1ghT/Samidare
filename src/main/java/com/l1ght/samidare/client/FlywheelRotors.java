package com.l1ght.samidare.client;

import com.l1ght.samidare.block.FanBlock;
import com.l1ght.samidare.block.FanBlock.RotorEntity;
import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.Shape;
import com.l1ght.samidare.client.sra.DynamicRenderPolicy;
import com.l1ght.samidare.registry.SamidareContent;
import com.l1ght.samidare.tabletop.SurfaceDevices;
import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.visual.DynamicVisual;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.api.visualization.VisualizerRegistry;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.visual.AbstractBlockEntityVisual;
import dev.engine_room.flywheel.lib.visual.SimpleDynamicVisual;
import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Flywheel owns meshes, per-instance buffers, renderer reloads, light and crumbling.
 * Only opaque moving submodels are eligible; no alternative terrain or glass pipeline. */
final class FlywheelRotors extends AbstractBlockEntityVisual<RotorEntity> implements SimpleDynamicVisual {
    private static final Map<String, Group> groups = new HashMap<>();
    private record Group(FanRenderer.Rotor rotor, PartialModel full, PartialModel far, AtomicInteger count) {}
    private final Group group;
    private final Object token = new Object();
    private TransformedInstance instance;
    private PartialModel current, unsupported;
    private boolean counted, failed;

    static boolean install() {
        var type = SamidareContent.FAN_BE.get();
        if (VisualizerRegistry.getVisualizer(type) != null) return false;
        FanRenderer.ROTORS.forEach((id,r) -> groups.put(id, new Group(r, PartialModel.of(r.model().id()),
                r.compact() == null ? null : PartialModel.of(r.compact().id()), new AtomicInteger())));
        SimpleBlockEntityVisualizer.builder(type).factory(FlywheelRotors::new).neverSkipVanillaRender().apply();
        return true;
    }

    private FlywheelRotors(VisualizationContext context, RotorEntity entity, float tick) {
        super(context, entity, tick);
        group = level instanceof ClientLevel && level == Minecraft.getInstance().level
                ? groups.get(BuiltInRegistries.BLOCK.getKey(blockState.getBlock()).getPath()) : null;
    }

    @Override public void beginFrame(DynamicVisual.Context frame) {
        if (group == null || failed) return;
        try {
            var state = blockEntity.getBlockState();
            boolean visible = level == Minecraft.getInstance().level && !blockEntity.isRemoved() && state.getBlock() == blockState.getBlock()
                    && state.getValue(BlockStateProperties.LIT) && !state.getOptionalValue(BlockStateProperties.OPEN).orElse(false)
                    && pos.distToCenterSqr(frame.camera().getPosition()) <= 64 * 64 && isVisible(frame.frustum());
            if (visible != counted) {
                group.count.addAndGet(visible ? 1 : -1);
                counted = visible;
            }
            int start = RotorBatches.threshold;
            if (!visible || group.count.get() < (instance == null ? start : start - start / 4)) {
                release();
                return;
            }
            var mesh = group.far != null && !DynamicRenderPolicy.draw(blockEntity, DynamicRenderPolicy.Part.BLADE_TIPS)
                    ? group.far : group.full;
            if (mesh == unsupported || mesh.get() == null || mesh.get() == Minecraft.getInstance().getModelManager().getMissingModel()) {
                release();
                return;
            }
            if (mesh != current) {
                release();
                // Resource packs may replace the rotor with sorted glass or custom layers.
                // Never take ownership of those, even if the Flywheel mesh is nonempty.
                var types = mesh.get().getRenderTypes(state, net.minecraft.util.RandomSource.create(42),
                        net.neoforged.neoforge.client.model.data.ModelData.EMPTY);
                for (var layer : types) {
                    if (layer != net.minecraft.client.renderer.RenderType.solid()
                            && layer != net.minecraft.client.renderer.RenderType.cutout()
                            && layer != net.minecraft.client.renderer.RenderType.cutoutMipped()) {
                        unsupported = mesh;
                        return;
                    }
                }
                var model = Models.partial(mesh);
                if (model.meshes().isEmpty()) { unsupported = mesh; return; }
                instance = instancerProvider().instancer(InstanceTypes.TRANSFORMED, model).createInstance();
                current = mesh;
                updateLight(frame.partialTick());
            }
            var r = group.rotor;
            float angle = ((level.getGameTime() % 360 + frame.partialTick()) * r.degreesPerTick()) % 360;
            float y = (float)(FanBlock.Outdoor.verticalOffset(state) + SurfaceDevices.offset(state, level, pos));
            float x0 = (float)r.x(), y0 = (float)r.y();
            instance.pose.identity().translate(visualPos.getX()+.5f, visualPos.getY()+y, visualPos.getZ()+.5f)
                    .rotateY((float)Math.toRadians(-Shape.rotY(state.getValue(FacingBlock.FACING))))
                    .translate(x0-.5f, y0, -.5f).rotateZ((float)Math.toRadians(angle)).translate(-x0, -y0, 0);
            instance.setChanged();
            if (RotorBatches.active.get(blockEntity) != token) RotorBatches.active.put(blockEntity, token);
            if (RotorBatches.PROFILE) RotorBatches.submitted.increment();
        } catch (RuntimeException | LinkageError error) {
            failed = true;
            _delete();
            com.mojang.logging.LogUtils.getLogger().warn("SRA: falling back to normal rotor at {}", pos, error);
        }
    }

    @Override public void updateLight(float tick) {
        if (instance != null) { instance.light(computePackedLight()); instance.setChanged(); }
    }
    @Override public void collectCrumblingInstances(Consumer<Instance> consumer) {
        if (instance != null) consumer.accept(instance);
    }
    private void release() {
        if (instance == null) return;
        RotorBatches.active.remove(blockEntity, token);
        var old = instance;
        instance = null;
        current = null;
        old.delete();
    }
    @Override protected void _delete() {
        release();
        if (counted) { group.count.decrementAndGet(); counted = false; }
    }
}

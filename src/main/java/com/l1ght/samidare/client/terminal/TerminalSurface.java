package com.l1ght.samidare.client.terminal;

import com.l1ght.samidare.client.Draw261;
import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.WindowRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;

/** A terminal owns a 2x virtual GUI, clipped 3D previews and a hardware pass.
 * Extraction snapshots geometry. The GUI renderer's fog binding and render thread are
 * reused on submission, without changing the real window or its depth attachment. */
public final class TerminalSurface implements AutoCloseable {
    private static final ScopedValue<TerminalSurface> ACTIVE = ScopedValue.newInstance();
    private static final ScopedValue<TerminalSurface> PAINT = ScopedValue.newInstance();
    private static final AtomicReference<TerminalSurface> PENDING = new AtomicReference<>();
    private final WindowRenderState window = new WindowRenderState();
    private final GuiRenderState state = new GuiRenderState();
    private final Minecraft mc = Minecraft.getInstance();
    private final TextureTarget screen;
    private final GuiRenderer gui;
    private final List<Layer> previews = new ArrayList<>();
    private final Identifier screenId;
    private final Layer housing = new Layer();
    private int used;
    private boolean dirty, hardware, closed;

    // The render target owns the GPU handles. The texture registry gets a non-owning alias.
    private static final class ScreenView extends AbstractTexture {
        ScreenView(TextureTarget target) {
            texture = target.getColorTexture();
            textureView = target.getColorTextureView();
            sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
        @Override public void close() { textureView = null; texture = null; }
    }

    TerminalSurface(int w, int h, int scale) {
        window.width = w * scale;
        window.height = h * scale;
        window.guiScale = scale;
        window.appropriateLineWidth = scale;
        screen = new TextureTarget("Samidare terminal", window.width, window.height, true);
        screenId = Identifier.fromNamespaceAndPath("samidare", "terminal/active_" + Integer.toHexString(System.identityHashCode(this)));
        mc.getTextureManager().register(screenId, new ScreenView(screen));
        gui = new GuiRenderer(state, mc.renderBuffers().bufferSource(), mc.gameRenderer.getSubmitNodeStorage(),
                mc.gameRenderer.getFeatureRenderDispatcher(), List.of());
    }
    Identifier id() { return screenId; }
    void paint(Consumer<GuiGraphicsExtractor> painter) {
        state.reset();
        used = 0;
        ScopedValue.where(PAINT, this).run(() -> painter.accept(new GuiGraphicsExtractor(mc, state, -1, -1)));
        dirty = true;
        PENDING.set(this);
    }
    static Layer preview(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        var self = PAINT.get();
        if (self.used == self.previews.size()) self.previews.add(self.new Layer());
        var pass = self.previews.get(self.used++);
        pass.begin(g, x, y, w, h, self.window.guiScale);
        return pass;
    }
    Layer hardware(GuiGraphicsExtractor g, int w, int h) {
        housing.begin(g, 0, 0, w, h, Math.min(2, mc.getWindow().getGuiScale()));
        hardware = true;
        PENDING.set(this);
        return housing;
    }
    public static WindowRenderState window(WindowRenderState actual) {
        return ACTIVE.isBound() ? ACTIVE.get().window : actual;
    }
    public static RenderTarget target(RenderTarget actual) {
        return ACTIVE.isBound() ? ACTIVE.get().screen : actual;
    }
    public static void flush(GpuBufferSlice fog) {
        if (ACTIVE.isBound()) return;
        var surface = PENDING.getAndSet(null);
        if (surface == null || surface.closed) return;
        var projection = RenderSystem.getProjectionMatrixBuffer();
        var type = RenderSystem.getProjectionType();
        var view = RenderSystem.getModelViewStack();
        view.pushMatrix().identity();
        try {
            if (surface.dirty) {
                for (int i = 0; i < surface.used; i++) surface.previews.get(i).submit();
                clear(surface.screen, 0xffebdec4);
                ScopedValue.where(ACTIVE, surface).run(() -> surface.gui.render(fog));
                surface.gui.endFrame();
                surface.dirty = false;
            }
            if (surface.hardware) {
                surface.housing.submit();
                surface.hardware = false;
            }
        } finally {
            view.popMatrix();
            RenderSystem.setProjectionMatrix(projection, type);
        }
    }
    private static void clear(TextureTarget target, int color) {
        RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(
                target.getColorTexture(), color, target.getDepthTexture(), 1.0);
    }
    final class Layer implements AutoCloseable {
        final SubmitNodeStorage nodes = new SubmitNodeStorage();
        private final Projection projection = new Projection();
        private final ProjectionMatrixBuffer matrix = new ProjectionMatrixBuffer("Samidare terminal 3D");
        private final RenderBuffers buffers = mc.renderBuffers();
        private final FeatureRenderDispatcher features = new FeatureRenderDispatcher(nodes, mc.getModelManager(),
                buffers.bufferSource(), mc.getAtlasManager(), buffers.outlineBufferSource(), buffers.crumblingBufferSource(),
                mc.font, mc.gameRenderer.getGameRenderState());
        private TextureTarget target;
        Draw261 mesh;
        void begin(GuiGraphicsExtractor g, int x, int y, int w, int h, int density) {
            int tw = w * density, th = h * density;
            if (target == null) target = new TextureTarget("Samidare terminal 3D", tw, th, true);
            else if (target.width != tw || target.height != th) target.resize(tw, th);
            projection.setupOrtho(-4096, 4096, w, h, true);
            mesh = new Draw261();
            nodes.clear();
            g.blit(target.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR),
                    x, y, x + w, y + h, 0, 1, 1, 0);
        }
        private void submit() {
            mesh.submit(new PoseStack(), nodes);
            clear(target, 0);
            var color = RenderSystem.outputColorTextureOverride;
            var depth = RenderSystem.outputDepthTextureOverride;
            RenderSystem.outputColorTextureOverride = target.getColorTextureView();
            RenderSystem.outputDepthTextureOverride = target.getDepthTextureView();
            try {
                RenderSystem.setProjectionMatrix(matrix.getBuffer(projection), ProjectionType.ORTHOGRAPHIC);
                mc.gameRenderer.getLighting().setupFor(Lighting.Entry.ITEMS_3D);
                features.renderAllFeatures();
                buffers.bufferSource().endBatch();
                features.endFrame();
            } finally {
                RenderSystem.outputDepthTextureOverride = depth;
                RenderSystem.outputColorTextureOverride = color;
                nodes.clear();
                mesh = null;
            }
        }
        @Override public void close() {
            features.close();
            matrix.close();
            if (target != null) target.destroyBuffers();
        }
    }
    @Override public void close() {
        if (closed) return;
        closed = true;
        PENDING.compareAndSet(this, null);
        gui.close();
        previews.forEach(Layer::close);
        housing.close();
        mc.getTextureManager().release(screenId);
        screen.destroyBuffers();
    }
}

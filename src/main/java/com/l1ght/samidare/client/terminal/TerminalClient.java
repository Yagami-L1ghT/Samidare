package com.l1ght.samidare.client.terminal;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.terminal.BuildExamples;
import com.l1ght.samidare.terminal.TerminalNetwork;
import com.l1ght.samidare.terminal.Terminals;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = Samidare.MOD_ID, value = Dist.CLIENT)
public final class TerminalClient {
    public record DeskView(Vec3 eye, Vec3 look) {}
    record Guide(ClientLevel world, BuildExamples.Example example, BlockPos origin, Direction direction,
                 java.util.Map<BlockPos, Integer> stepByCell) {
        Guide(ClientLevel world, BuildExamples.Example example, BlockPos origin, Direction direction) {
            this(world, example, origin, direction, trackedCells(example, origin, direction));
        }

        private static java.util.Map<BlockPos, Integer> trackedCells(BuildExamples.Example example, BlockPos origin, Direction direction) {
            var positions = new java.util.HashMap<BlockPos, Integer>();
            var rotation = BuildExamples.rotation(direction);
            for (int i = 0; i < example.steps().size(); i++) {
                for (var cell : example.steps().get(i).cells()) positions.putIfAbsent(origin.offset(cell.at().rotate(rotation)), i);
            }
            return java.util.Map.copyOf(positions);
        }

        int current(int from) {
            for (int i = from; i < example.steps().size(); i++) {
                if (!example.steps().get(i).matches(world, origin, direction)) return i;
            }
            return example.steps().size();
        }
    }

    private record Site(ClientLevel world, long session, BuildExamples.Example example, Direction direction) {}

    static Guide guide;
    private static Site site;
    private static boolean sendingOrigin;
    private static int currentStep;
    private static int earliestChanged = Integer.MAX_VALUE;
    private static BlockPos candidate;
    private static boolean candidateValid;
    private static final KeyMapping ROTATE_SITE = new KeyMapping("key.samidare.rotate_site", new IKeyConflictContext() {
        @Override public boolean isActive() { return site != null && Minecraft.getInstance().screen == null; }
        @Override public boolean conflicts(IKeyConflictContext other) { return this == other; }
    }, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, com.l1ght.samidare.client.SamidareClient.KEY_GROUP);

    private TerminalClient() {}

    public static boolean choosingSite() { return site != null; }

    static int guideProgress() { return currentStep; }

    public static void open(TerminalNetwork.Open data) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        site = null;
        candidate = null;
        sendingOrigin = false;
        restoreGuide(mc.level, data.guide());
        mc.setScreen(new TerminalScreen(data));
    }

    public static void exchangeChanged(boolean enabled) {
        if (Minecraft.getInstance().screen instanceof TerminalScreen terminal) terminal.exchangeChanged(enabled);
    }

    public static void receipt(TerminalNetwork.Receipt data) {
        if (Minecraft.getInstance().screen instanceof TerminalScreen terminal) terminal.receipt(data);
    }

    static void pickSite(TerminalNetwork.Open open, BuildExamples.Example example, Direction direction) {
        var mc = Minecraft.getInstance();
        site = new Site(mc.level, open.session(), example, direction);
        sendingOrigin = false;
        candidate = null;
        updateCandidate(mc);
    }

    static void stop(TerminalNetwork.Open open) {
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new TerminalNetwork.StopGuide(open.session()));
    }

    private static void restoreGuide(ClientLevel world, TerminalNetwork.Guide data) {
        var example = data == null ? null : BuildExamples.get(data.example());
        guide = example == null ? null : new Guide(world, example, data.origin(), data.direction());
        currentStep = guide == null ? 0 : guide.current(0);
        earliestChanged = Integer.MAX_VALUE;
    }

    public static void guideBlockChanged(ClientLevel world, BlockPos pos) {
        var active = guide;
        if (active == null || active.world() != world) return;
        Integer step = active.stepByCell().get(pos);
        if (step != null) earliestChanged = Math.min(earliestChanged, step);
    }

    public static void guideReply(TerminalNetwork.GuideReply reply) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        if (site != null && site.session == reply.session()) {
            sendingOrigin = false;
            if (reply.status() == TerminalNetwork.GuideStatus.BAD_ORIGIN) {
                mc.player.sendOverlayMessage(t("invalid_origin"));
                return;
            }
            site = null;
            if (reply.status() == TerminalNetwork.GuideStatus.STARTED) {
                restoreGuide(mc.level, reply.guide());
                if (currentStep == guide.example.steps().size()) mc.player.sendOverlayMessage(t("built"));
            } else mc.player.sendOverlayMessage(t("receipt.closed"));
        } else if (mc.screen instanceof TerminalScreen screen && screen.session() == reply.session()) {
            if (reply.status() == TerminalNetwork.GuideStatus.STOPPED) restoreGuide(mc.level, null);
            screen.guideReply(reply.status());
        }
    }

    private static BlockPos aimedSupport(Minecraft mc) {
        return mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && hit.getDirection() == Direction.UP ? hit.getBlockPos() : null;
    }

    @SubscribeEvent
    public static void selectOrigin(InputEvent.InteractionKeyMappingTriggered event) {
        var mc = Minecraft.getInstance();
        if (site == null || mc.player == null || mc.screen != null || mc.level != site.world || !event.isUseItem()) return;
        event.setSwingHand(false);
        event.setCanceled(true);
        if (sendingOrigin) return;
        if (mc.player.isShiftKeyDown()) {
            site = null;
            mc.player.sendOverlayMessage(t("pick_cancelled"));
            return;
        }
        var support = aimedSupport(mc);
        if (support == null || !site.example.validOrigin(mc.level, support, site.direction)) {
            mc.player.sendOverlayMessage(t(support == null ? "pick_origin" : "invalid_origin"));
            return;
        }
        sendingOrigin = true;
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new TerminalNetwork.Follow(site.session, site.example.id(), site.direction, support));
    }

    public static void models(com.l1ght.samidare.client.model.SceneBake261.Register event) {
        for (var device : Terminals.Device.values()) {
            for (String id : TerminalGraphics.geometry(device).models()) event.register(TerminalGraphics.model(id));
        }
        TerminalGraphics.geometry(Terminals.Device.PHONE).keys().keySet()
                .forEach(key -> event.register(TerminalGraphics.model("phone_key_" + key)));
    }

    @SubscribeEvent
    public static void keyMappings(RegisterKeyMappingsEvent event) { event.register(ROTATE_SITE); }

    @SubscribeEvent
    public static void reload(AddClientReloadListenersEvent event) { event.addListener(net.minecraft.resources.Identifier.fromNamespaceAndPath("samidare", "terminal_languages"), new TerminalCatalog.Languages()); }

    @SubscribeEvent
    public static void login(ClientPlayerNetworkEvent.LoggingIn event) { BuildExamples.prepare(); }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        TerminalCatalog.clear();
        site = null;
        candidate = null;
        sendingOrigin = false;
        restoreGuide(null, null);
    }

    public static void laptopModel(com.l1ght.samidare.client.model.SceneBake261.Bake event) {
        LaptopModel.wrap(event);
    }

    public record GuideStep() implements net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty {
        public static final com.mojang.serialization.MapCodec<GuideStep> CODEC = com.mojang.serialization.MapCodec.unit(new GuideStep());
        @Override public com.mojang.serialization.MapCodec<GuideStep> type() { return CODEC; }
        @Override public float get(net.minecraft.world.item.ItemStack stack, net.minecraft.client.multiplayer.ClientLevel level,
                net.minecraft.world.entity.ItemOwner player, int seed) {
            return player == Minecraft.getInstance().player
                        && guide != null && guide.example.id().equals("ramp") ? currentStep + 1 : 0;
        }
    }

    @SubscribeEvent
    public static void property(net.neoforged.neoforge.client.event.RegisterRangeSelectItemModelPropertyEvent event) {
        event.register(Terminals.id("guide_step"), GuideStep.CODEC);
    }

    @SubscribeEvent
    public static void hands(RenderHandEvent event) {
        if (Minecraft.getInstance().screen instanceof TerminalScreen) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void crosshair(RenderGuiLayerEvent.Pre event) {
        if (event.getName().equals(VanillaGuiLayers.CROSSHAIR)
                && Minecraft.getInstance().screen instanceof TerminalScreen) event.setCanceled(true);
    }

    public static DeskView laptopView() {
        var mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.screen instanceof TerminalScreen screen) || screen.device() != Terminals.Device.LAPTOP) return null;
        var pos = screen.desk();
        var state = mc.level.getBlockState(pos);
        if (!state.is(Terminals.laptop.get())) return null;
        var facing = state.getValue(FacingBlock.FACING);
        var geometry = TerminalGraphics.geometry(Terminals.Device.LAPTOP);
        float[] r = geometry.panel();
        var matrix = TerminalGraphics.deskGeometry(pos, facing, Vec3.atLowerCornerOf(pos),
                Terminals.Laptop.offset(state, mc.level, pos));
        var localCenter = matrix.transformPosition(new Vector3f((r[0] + r[2]) / 32, (r[1] + r[3]) / 32, r[4] / 16));
        var screenCenter = Vec3.atLowerCornerOf(pos).add(localCenter.x, localCenter.y, localCenter.z);
        double aspect = (double)mc.getWindow().getWidth() / mc.getWindow().getHeight();
        double halfHeight = Math.max(.338, .54 / aspect);
        double distance = Mth.clamp(halfHeight / Math.tan(mc.options.fov().get() * Mth.DEG_TO_RAD * .5), .36, .91);
        var look = screenCenter.add(0, -.055, 0);
        var eye = look.add(facing.getStepX() * distance * .91, distance * .415, facing.getStepZ() * distance * .91);
        return new DeskView(eye, look);
    }

    @SubscribeEvent
    public static void worldScreen(RenderLevelStageEvent.AfterLevel event) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof TerminalScreen screen && screen.device() == Terminals.Device.LAPTOP) {
            var state = mc.level.getBlockState(screen.desk());
            if (state.is(Terminals.laptop.get())) screen.drawDesk(state.getValue(FacingBlock.FACING),
                    Terminals.Laptop.offset(state, mc.level, screen.desk()), event);
            return;
        }
        if (mc.screen != null) return;
        if (site != null && site.world == mc.level) {
            if (candidate != null) marker(event, candidate.above(), site.direction, candidateValid, site.example.bounds(site.direction), null);
        } else if (guide != null && guide.world == mc.level && currentStep < guide.example.steps().size()) {
            var step = guide.example.steps().get(currentStep);
            var target = step.target(guide.origin, guide.direction);
            if (near(mc, target)) marker(event, target, guide.direction, true, null, step.attachmentAt(guide.origin, guide.direction));
        }
    }

    private record MountMarker(BuildExamples.Attachment attachment, VoxelShape shape, GuideFace face) {}
    private static MountMarker mountMarker;

    private static void marker(RenderLevelStageEvent event, BlockPos target, Direction direction, boolean valid, AABB bounds,
                               BuildExamples.Attachment mount) {
        var mc = Minecraft.getInstance();
        var camera = event.getLevelRenderState().cameraRenderState.pos;
        var pose = new PoseStack();
        pose.mulPose(event.getModelViewMatrix());
        // Keep line vertices camera-relative before narrowing to floats.
        var offset = camera.scale(-1);
        var buffers = mc.renderBuffers().bufferSource();
        var line = buffers.getBuffer(net.minecraft.client.renderer.rendertype.RenderTypes.lines());
        var box = new AABB(target).inflate(.01).move(offset);
        com.l1ght.samidare.client.Lines261.box(pose, line, box, .98f, valid ? .69f : .22f, .18f, .95f);
        if (mount == null) {
            double x = target.getX() + .5 + .47 * direction.getStepX() - camera.x;
            double z = target.getZ() + .5 + .47 * direction.getStepZ() - camera.z;
            com.l1ght.samidare.client.Lines261.box(pose, line, new AABB(x - .13, box.minY + .03, z - .13,
                    x + .13, box.minY + .09, z + .13), 1, valid ? .81f : .44f, .31f, 1);
        } else if (mc.level.hasChunkAt(mount.support())) {
            var shape = GuideFace.shape(mc.level, mount);
            if (mountMarker == null || !mountMarker.attachment.equals(mount) || mountMarker.shape != shape) {
                mountMarker = new MountMarker(mount, shape, GuideFace.on(mount, shape));
            }
            if (mountMarker.face != null) {
                var frame = pose.last();
                for (var edge : mountMarker.face.segments()) {
                    var tangent = edge.b().subtract(edge.a()).normalize();
                    var a = edge.a().add(offset);
                    var b = edge.b().add(offset);
                    line.addVertex(frame, (float)a.x, (float)a.y, (float)a.z)
                            .setColor(GuideFace.WORLD_INK).setNormal(frame, (float)tangent.x, (float)tangent.y, (float)tangent.z).setLineWidth(2f);
                    line.addVertex(frame, (float)b.x, (float)b.y, (float)b.z)
                            .setColor(GuideFace.WORLD_INK).setNormal(frame, (float)tangent.x, (float)tangent.y, (float)tangent.z).setLineWidth(2f);
                }
            }
        }
        if (bounds != null) {
            var footprint = new AABB(bounds.minX, .025, bounds.minZ, bounds.maxX, .075, bounds.maxZ).move(target).move(offset);
            com.l1ght.samidare.client.Lines261.box(pose, line, footprint, .98f, valid ? .69f : .22f, .18f, .72f);
        }
        buffers.endBatch(net.minecraft.client.renderer.rendertype.RenderTypes.lines());
    }

    private static boolean near(Minecraft mc, BlockPos target) {
        return mc.level.hasChunkAt(target) && mc.player.distanceToSqr(Vec3.atCenterOf(target)) <= 24 * 24;
    }

    @SubscribeEvent
    public static void guideHint(RenderGuiLayerEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (!event.getName().equals(VanillaGuiLayers.OVERLAY_MESSAGE) || mc.screen != null || mc.player == null) return;
        var gui = event.getGuiGraphics();
        if (site != null) {
            var direction = t("direction." + site.direction.getName());
            var status = candidate == null ? t("aim_floor", direction)
                    : t(candidateValid ? "origin_candidate" : "origin_blocked", candidate.above().toShortString(), direction);
            drawHint(gui, status, gui.guiHeight() - 83, candidate == null || candidateValid ? 0xffffdb9f : 0xffff9b82);
            drawHint(gui, t("site_controls", ROTATE_SITE.getTranslatedKeyMessage()), gui.guiHeight() - 69, 0xfff2e9d8);
            return;
        }
        if (guide == null || guide.world != mc.level || currentStep >= guide.example.steps().size()) return;
        var step = guide.example.steps().get(currentStep);
        var target = step.target(guide.origin, guide.direction);
        if (!near(mc, target)) return;
        var mount = step.attachmentAt(guide.origin, guide.direction);
        int y = gui.guiHeight() - (mount == null ? 82 : 95);
        int center = gui.guiWidth() / 2;
        var progress = t("world_step", currentStep + 1, guide.example.steps().size(), target.toShortString());
        drawHint(gui, progress, y, 0xffffdb9f);
        if (mount != null) {
            y += 13;
            drawHint(gui, t("world_click_face", mount.support().toShortString(), mount.label()), y, GuideFace.WORLD_INK);
        }
        var problem = step.placementHint(mc.level, guide.origin, guide.direction);
        var lines = mc.font.split(problem == null ? step.hint(guide.direction) : problem, gui.guiWidth() - 24);
        for (int i = 0; i < lines.size(); i++) {
            var line = lines.get(i);
            int width = mc.font.width(line);
            gui.fill(center - width / 2 - 3, y + 10 + i * 11, center + (width + 1) / 2 + 3, y + 20 + i * 11, 0x960e0c09);
            gui.text(mc.font, line, center - width / 2, y + 11 + i * 11, 0xfff2e9d8);
        }
    }

    private static void drawHint(net.minecraft.client.gui.GuiGraphicsExtractor gui, Component text, int y, int color) {
        var font = Minecraft.getInstance().font;
        int width = font.width(text);
        gui.textWithBackdrop(font, text, (gui.guiWidth() - width) / 2, y, width, color);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        var world = mc.level;
        if (guide != null && guide.world != world) restoreGuide(world, null);
        if (site != null && site.world != world) {
            site = null;
            sendingOrigin = false;
        }
        if (world == null || mc.player == null) return;
        boolean refresh = world.getGameTime() % 5 == 0;
        if (refresh && guide != null) {
            int previous = currentStep;
            currentStep = guide.current(Math.min(currentStep, earliestChanged));
            earliestChanged = Integer.MAX_VALUE;
            if (mc.screen == null && site == null) {
                if (currentStep != previous && currentStep == guide.example.steps().size()) {
                    mc.player.sendOverlayMessage(t("built"));
                }
            }
        }
        boolean rotated = false;
        while (ROTATE_SITE.consumeClick()) {
            if (site != null && mc.screen == null && !sendingOrigin) {
                site = new Site(site.world, site.session, site.example, site.direction.getClockWise());
                rotated = true;
            }
        }
        if (mc.screen == null && site != null && (rotated || refresh || !java.util.Objects.equals(candidate, aimedSupport(mc)))) {
            updateCandidate(mc);
        }
    }

    private static void updateCandidate(Minecraft mc) {
        candidate = aimedSupport(mc);
        candidateValid = candidate != null && site.example.validOrigin(mc.level, candidate, site.direction);
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("terminal.samidare." + key, args);
    }
}

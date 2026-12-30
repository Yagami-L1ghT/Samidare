package com.l1ght.samidare.client;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.ExportedMultiBlock;
import com.l1ght.samidare.block.RevolvingDoorBlock;
import com.l1ght.samidare.client.settings.ClientSettings;
import com.l1ght.samidare.client.terminal.TerminalClient;
import com.l1ght.samidare.placement.BuildItem;
import com.l1ght.samidare.placement.PlacementTurn;
import com.l1ght.samidare.tabletop.SurfaceTarget;
import com.l1ght.samidare.tabletop.Tabletop;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.TickEvent.ClientTickEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import com.l1ght.samidare.platform.Messages;
import org.lwjgl.glfw.GLFW;

/** Local, read-only construction cursor. Ordinary building blocks do not enter this path. */
@EventBusSubscriber(modid = Samidare.MOD_ID, value = Dist.CLIENT)
public final class PlacementPreview {
    private static final KeyMapping ROTATE = new KeyMapping("settings.samidare.rotate", new IKeyConflictContext() {
        @Override public boolean isActive() { return CourtClient.holding() || plan != null && held(Minecraft.getInstance()) != null; }
        @Override public boolean conflicts(IKeyConflictContext other) { return this == other; }
    }, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.samidare");
    private static ClientLevel world;
    private static BuildItem selected;
    private static int slot;
    private static Direction locked;
    private static boolean diagonal;
    private static Aim previous;
    private static BuildItem.Plan plan;
    private static PreviewMesh mesh;
    private static int checked;
    private static com.l1ght.samidare.tabletop.TrayMove.Pick moving;
    private static PreviewMesh carryMesh;
    private static int carryTick;
    private static BlockPos carryAim;
    private static BuildItem.Plan carryPlan;
    private static boolean dirty;
    private record Aim(BlockPos pos, Direction face, Direction look, boolean sneaking, boolean occupied,
                       int x, int y, int z, int yaw) {}

    public static Component keyName() { return ROTATE.getTranslatedKeyMessage(); }
    public static void keys(RegisterKeyMappingsEvent e) { e.register(ROTATE); }
    public static void reload(ModelEvent.BakingCompleted e) { clear(); }
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut e) { clear(); }

    private static void clear() {
        previous = null;
        moving=null;carryMesh=null;carryAim=null;carryPlan=null;
        mesh = null;
        plan = null;
        locked = null;
        diagonal = false;
        selected = null;
        world = null;
        dirty = false;
    }
    private static BuildItem held(Minecraft mc) {
        var p = mc.player;
        if (p == null || mc.level == null || mc.screen != null || mc.getCameraEntity() != p || p.isSpectator()
                || !(p.getMainHandItem().getItem() instanceof BuildItem item) || !ClientSettings.preview()
                || TerminalClient.choosingSite() || !item.supportsPreview()) return null;
        return item;
    }
    private static BuildItem select(Minecraft mc) {
        var item = held(mc);
        if (item == null) { if (selected != null) clear(); return null; }
        if (selected != item || slot != mc.player.getInventory().selected || world != mc.level) {
            clear();
            selected = item;
            slot = mc.player.getInventory().selected;
            world = mc.level;
        }
        return item;
    }
    @SubscribeEvent public static void tick(ClientTickEvent e) {
        if(e.phase!=net.neoforged.neoforge.event.TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        var item = select(mc);
        while (ROTATE.consumeClick()) {
            if (mc.screen == null && CourtClient.holding()) { CourtClient.open(); continue; }
            if (item == null || plan == null || !(mc.hitResult instanceof BlockHitResult hit)
                    || hit.getType() != HitResult.Type.BLOCK) continue;
            var base=mc.level.getBlockState(hit.getBlockPos());
            var id=Tabletop.id(item.getBlock().defaultBlockState());
            boolean free=item.getBlock() instanceof com.l1ght.samidare.block.ParkedTwoWheeler || Tabletop.isSmall(id) && Tabletop.isTable(base)
                    && (hit.getDirection()==Direction.UP || hit instanceof SurfaceTarget)
                    && !com.l1ght.samidare.tabletop.HomeSurfaces.mount(base,id)
                    && !Tabletop.id(base).equals("induction_hob");
            if (locked==null) locked=mc.player.getDirection();
            if (!free || diagonal) locked=locked.getClockWise();
            diagonal=free && !diagonal;
            previous = null;
        }
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void beforeUse(RightClickBlock e) {
        if (!e.getLevel().isClientSide) return;
        PlacementTurn.bind(e, null);
        if(e.getHand()==InteractionHand.MAIN_HAND && moving!=null){
            moving=null;carryMesh=null;
            if(e.getItemStack().isEmpty())return;
        }
        if(e.getHand()==InteractionHand.MAIN_HAND&&e.getItemStack().isEmpty()){
            var state=e.getLevel().getBlockState(e.getPos());
            if(e.getEntity().isShiftKeyDown() && Tabletop.id(state).equals("serving_tray")){
                moving=com.l1ght.samidare.tabletop.TrayMove.pick(e.getLevel(),e.getPos(),state);
                carryMesh=null;carryAim=null;
            }
        }
        var mc = Minecraft.getInstance();
        if (e.getEntity() != mc.player || e.getHand() != InteractionHand.MAIN_HAND || select(mc) == null
                || locked == null || e.getItemStack().getItem() != selected) return;
        // This event runs before MultiPlayerGameMode sends vanilla's use packet, on the same connection.
        PlacementTurn.bind(e, locked, diagonal);
        Messages.sendToServer(new PlacementTurn.Turn(e.getHand(), e.getPos(), e.getFace(), locked, diagonal));
    }
    public static void changed(ClientLevel level, BlockPos pos) {
        if (level == world && mesh != null && mesh.near(pos)) dirty = true;
    }
    private static boolean opensInstead(Minecraft mc, BlockHitResult hit) {
        if (mc.player.isSecondaryUseActive()) return false;
        var block = mc.level.getBlockState(hit.getBlockPos()).getBlock();
        return block instanceof DoorBlock || block instanceof ExportedMultiBlock.Gate || block instanceof RevolvingDoorBlock
                || block instanceof com.l1ght.samidare.block.konbini.DoorBlock door
                && door.kind != com.l1ght.samidare.block.konbini.DoorBlock.Kind.AUTO;
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        var mc = Minecraft.getInstance();
        if(moving!=null&&mc.player!=null&&mc.level!=null){
            if(moving.world().get()!=mc.level||moving.until()<mc.level.getGameTime()){
                moving=null;carryMesh=null;
            }else if(mc.player.getMainHandItem().isEmpty() && ClientSettings.preview() && mc.hitResult instanceof BlockHitResult aim && aim.getType()==HitResult.Type.BLOCK && mc.screen==null){
                if(!aim.getBlockPos().equals(carryAim)||carryTick!=mc.player.tickCount){
                    carryTick=mc.player.tickCount;carryAim=aim.getBlockPos().immutable();
                    var dst=carryAim.above();var state=moving.state();var src=moving.source();
                    if(!mc.level.hasChunkAt(src)||!mc.level.hasChunkAt(dst))return;
                    var dy=com.l1ght.samidare.tabletop.SurfaceDevices.offset(state,mc.level,dst)-com.l1ght.samidare.tabletop.SurfaceDevices.offset(state,mc.level,src);
                    carryPlan=new BuildItem.Plan(java.util.List.of(new BuildItem.Cell(src,state)),
                        new net.minecraft.world.phys.Vec3(dst.getX()-src.getX(),dst.getY()-src.getY()+dy,dst.getZ()-src.getZ()),
                        com.l1ght.samidare.tabletop.TrayMove.valid(mc.player,moving,aim));
                    if(carryMesh==null)carryMesh=PreviewMesh.bake(mc,carryPlan);
                }
                if(carryMesh!=null)carryMesh.draw(mc,e,carryPlan);
                return;
            }
        }
        var item = select(mc);
        if (item == null) return;
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK || opensInstead(mc, hit)) {
            previous = null; plan = null; mesh = null; return;
        }
        var player = mc.player;
        var look = locked == null ? player.getDirection() : locked;
        var pos = hit.getBlockPos().immutable();
        var pt = hit.getLocation();
        boolean small = Tabletop.isSmall(Tabletop.id(item.getBlock().defaultBlockState()));
        // Small d茅cor follows the same grid as SurfacePiece. A door hinge instead uses the
        // exact side of centre. Do not coalesce clicks on opposite sides of a seam.
        int steps = small ? 32 : 256;
        var aim = new Aim(pos, hit.getDirection(), look, player.isSecondaryUseActive(), hit instanceof SurfaceTarget,
                small ? (int)Math.round((pt.x-pos.getX())*steps) : (int)Math.floor((pt.x-pos.getX())*steps),
                (int)Math.floor((pt.y-pos.getY())*steps),
                small ? (int)Math.round((pt.z-pos.getZ())*steps) : (int)Math.floor((pt.z-pos.getZ())*steps), small ? 0 : Math.floorMod((int)Math.floor(player.getYRot()/45), 2));
        // Block changes invalidate immediately. Also recheck moving entity collisions at tick rate,
        // not frame rate. Large assemblies get a lower idle validation budget.
        int interval = plan != null && plan.cells().size() > 32 ? 4 : 1;
        if (dirty || !aim.equals(previous) || player.tickCount - checked >= interval) {
            var next = item.preview(player, InteractionHand.MAIN_HAND, hit, look, diagonal);
            if (next == null) mesh = null;
            else if (dirty || mesh == null || !next.cells().equals(plan.cells())) mesh = PreviewMesh.bake(mc, next);
            previous = aim;
            plan = next;
            checked = player.tickCount;
            dirty = false;
        }
        if (mesh != null) mesh.draw(mc, e, plan);
    }
    private PlacementPreview() {}
}

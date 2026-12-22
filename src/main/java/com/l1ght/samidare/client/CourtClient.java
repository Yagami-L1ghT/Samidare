package com.l1ght.samidare.client;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.client.settings.ClientSettings;
import com.l1ght.samidare.court.CourtPackets.Click;
import com.l1ght.samidare.court.CourtStore;
import com.l1ght.samidare.court.CourtTool;
import com.l1ght.samidare.court.CourtTool.Plan;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import static com.l1ght.samidare.court.CourtGeometry.*;

@EventBusSubscriber(modid=Samidare.MOD_ID,value=Dist.CLIENT)
public final class CourtClient {
    private CourtClient() {}
    private static final Identifier WHITE=Identifier.withDefaultNamespace("textures/misc/white.png");
    static Mode mode=Mode.LINE;
    static int width=2,snap=16,gap=32,copies=1;
    private static ClientLevel world;
    private static int slot,plane,checked;
    private static long draft;
    private static final List<Point> pins=new ArrayList<>();
    private static boolean pressing,attacking;
    private static Aim cursor;
    private static Component message;
    private static int until;
    private record Aim(Click click,Point point,int plane,Plan plan,CourtTool.Purpose purpose,int stock) {}
    static net.minecraft.network.chat.MutableComponent text(String key,Object... args) { return Component.translatable("court.samidare."+key,args); }
    static Component label(Mode m) { return text(m.name().toLowerCase(Locale.ROOT)); }
    static String decimal(double v) { return String.format(Locale.ROOT,"%.2f",v).replaceAll("\\.?0+$",""); }
    static boolean holding() {
        var mc=Minecraft.getInstance();
        return mc.level!=null && mc.player!=null && !mc.player.isSpectator() && mc.getCameraEntity()==mc.player
                && CourtTool.held(mc.player.getMainHandItem());
    }
    private static boolean active() { return holding() && Minecraft.getInstance().screen==null && mode!=Mode.PRESET; }
    static void clear() { pins.clear(); draft=ThreadLocalRandom.current().nextLong(1,Long.MAX_VALUE); cursor=null; message=null; }
    static void open() { Minecraft.getInstance().setScreen(new CourtScreen()); }
    static void choose(Mode m) { mode=m; clear(); }
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut e) {
        world=null; clear(); pressing=attacking=false; mode=Mode.LINE;
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        var mc=Minecraft.getInstance();
        if(!mc.options.keyUse.isDown()) pressing=false;
        if(!mc.options.keyAttack.isDown()) attacking=false;
        if(!holding()) { if(world!=null) { clear(); world=null; } return; }
        if(world!=mc.level || slot!=mc.player.getInventory().getSelectedSlot()) { world=mc.level; slot=mc.player.getInventory().getSelectedSlot(); clear(); }
        if(active()) cursor=aim(mc);
    }
    static void undo() {
        if(!pins.isEmpty()) { pins.removeLast(); cursor=null; message=null; return; }
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(Click.undo());
    }
    @SubscribeEvent public static void key(InputEvent.Key e) {
        if(e.getAction()==GLFW.GLFW_PRESS && e.getKey()==GLFW.GLFW_KEY_Z && net.minecraft.client.Minecraft.getInstance().hasControlDown() && active()) undo();
    }
    @SubscribeEvent public static void scroll(InputEvent.MouseScrollingEvent e) {
        if(!holding() || !net.minecraft.client.Minecraft.getInstance().hasShiftDown() || e.getScrollDeltaY()==0 || Minecraft.getInstance().screen!=null) return;
        e.setCanceled(true);
        choose(Mode.values()[Math.floorMod(mode.ordinal()+(e.getScrollDeltaY()>0 ? -1 : 1),Mode.values().length)]);
    }
    private static Aim aim(Minecraft mc) {
        if(!(mc.hitResult instanceof BlockHitResult hit) || hit.getType()!=HitResult.Type.BLOCK || hit.getDirection()!=Direction.UP) return null;
        var floor=hit.getBlockPos(); var loc=hit.getLocation();
        int h=CourtStore.height(mc.level.getBlockState(floor)); int y=2*floor.getY()+h;
        int x=(int)Math.round(32*(loc.x-floor.getX())),z=(int)Math.round(32*(loc.z-floor.getZ()));
        var raw=new Point(floor.getX()+x/32d,floor.getZ()+z/32d);
        boolean pick=mode==Mode.PARALLEL || mode==Mode.ERASE;
        var selected=pick && h!=0 ? CourtTool.pick(mc.level,floor,h,raw) : null;
        var c=new Click(draft,pins.size(),mode,floor,x,z,width,snap,gap,copies,selected==null ? 0 : selected.id());
        Point pt=pick ? raw : raw.snap(snap);
        int target=pins.isEmpty() ? y : plane;
        var purpose=ClientSettings.preview() ? CourtTool.Purpose.PREVIEW : CourtTool.Purpose.HUD;
        int stock=mc.player.isCreative() ? Integer.MAX_VALUE : mc.player.getMainHandItem().getCount();
        if(cursor!=null && h!=0 && y==cursor.plane && cursor.purpose==purpose && cursor.stock==stock
                && mc.player.tickCount-checked<5) {
            if(cursor.click.equals(c)) return cursor;
            // Keep the actual hit for reach/protection; only geometry follows the snapped point.
            var old=cursor.click;
            if(!pick && pt.equals(cursor.point) && old.floor().equals(floor) && old.draft()==draft
                    && old.mode()==mode && old.step()==pins.size() && old.width()==width && old.snap()==snap)
                return new Aim(c,pt,target,cursor.plan,purpose,stock);
        }
        checked=mc.player.tickCount;
        var points=new ArrayList<>(pins); points.add(pt);
        // The chord between the first two pins of an arc is a guide only. A missing floor
        // on this chord is legal: the final curve may go around the gap.
        Plan p=pick || !pins.isEmpty() ? CourtTool.plan(mc.level,c,target,points,selected,purpose) : new Plan(List.of(),null,0);
        if(h==0 || target!=y) p=new Plan(p.strokes(),"floor",p.count());
        else if(p.valid() && mode!=Mode.ERASE && stock<p.strokes().size())
            p=new Plan(p.strokes(),"cost",p.count());
        return new Aim(c,pt,h==0 && pins.isEmpty() ? (int)Math.round(loc.y*2) : target,p,purpose,stock);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void input(InputEvent.InteractionKeyMappingTriggered e) {
        if(!active() || e.isPickBlock()) return;
        e.setCanceled(true); e.setSwingHand(false);
        if(e.isAttack()) {
            if(!attacking && !pins.isEmpty()) undo();
            attacking=true; return;
        }
        if(!e.isUseItem() || pressing || e.getHand()!=InteractionHand.MAIN_HAND) return;
        pressing=true;
        var mc=Minecraft.getInstance(); cursor=null;
        if(world!=mc.level || slot!=mc.player.getInventory().getSelectedSlot()) {
            world=mc.level; slot=mc.player.getInventory().getSelectedSlot(); clear();
        }
        var target=aim(mc);
        if(target==null || !target.plan.valid()) {
            show(target==null ? "floor" : target.plan.error()); return;
        }
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(target.click);
        mc.player.swing(InteractionHand.MAIN_HAND);
        if(pins.size()+1==mode.clicks) clear();
        else { pins.add(target.point); plane=target.plane; message=null; }
    }
    private static void show(String key) {
        var mc=Minecraft.getInstance(); if(mc.player==null) return;
        message=text(key); until=mc.player.tickCount+45;
    }
    public static void result(long id,String key) {
        if(id==draft && !key.equals("painted")) clear();
        cursor=null; show(key);
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post e) {
        var mc=Minecraft.getInstance();
        if(mc.options.hideGui || mc.screen!=null || !holding()) return;
        var g=e.getGuiGraphics(); int x=g.guiWidth()/2, y=g.guiHeight()-91;
        var title=Component.empty().append(label(mode)).append("  ");
        if(mode!=Mode.PRESET && mode!=Mode.ERASE) {
            int w=mode==Mode.PARALLEL && cursor!=null && !cursor.plan.strokes().isEmpty() ? cursor.plan.strokes().getFirst().stroke().width() : width;
            title.append(text("width",w));
            if(cursor!=null && !cursor.plan.strokes().isEmpty()) {
                var path=cursor.plan.strokes().getFirst().stroke().path();
                if(path.sweep()!=0) title.append("   R "+decimal(path.radius()));
                title.append("   ").append(text("tiles",cursor.plan.count()));
            }
        }
        Component hint=mode==Mode.PRESET ? text("old") : mode==Mode.PARALLEL ? text("repeat",copies,decimal(gap/32d))
                : mode==Mode.ERASE ? text("select") : text("point",pins.size()+1,mode.clicks,grid());
        boolean invalid=cursor!=null && !cursor.plan.valid();
        if(invalid) hint=text(cursor.plan.error());
        if(message!=null && until>mc.player.tickCount) hint=message;
        g.centeredText(mc.font,title,x,y,0xfff8e6);
        g.centeredText(mc.font,hint,x,y+11,invalid ? 0xff8880 : 0x97fce4);
        if(ClientSettings.showHints()) g.centeredText(mc.font,text("hint",PlacementPreview.keyName()),x,y+22,0xf6edbd);
    }
    static String grid() { return snap==32 ? "1" : "1/"+(32/snap); }
    private static List<Point> marker(Point p) {
        return List.of(new Point(p.x()-.10,p.z()),new Point(p.x(),p.z()+.10),new Point(p.x()+.10,p.z()),new Point(p.x(),p.z()-.10));
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent.AfterLevel event) {
        if(!active() || !ClientSettings.preview() || cursor==null) return;
        var camera=event.getLevelRenderState().cameraRenderState.pos; var pose=new PoseStack(); pose.mulPose(event.getModelViewMatrix());
        var source=Minecraft.getInstance().renderBuffers().bufferSource();
        var type=net.minecraft.client.renderer.rendertype.RenderTypes.entityTranslucent(WHITE); var v=source.getBuffer(type);
        var color=!cursor.plan.valid() ? 0xccff3640 : mode==Mode.ERASE ? 0xe6ff932c : 0xc035ffe4;
        double y=cursor.plane*.5+.009-camera.y;
        for(var d:cursor.plan.strokes()) for(var entry:d.tiles().entrySet()) {
            var cell=entry.getKey();
            for(var poly:entry.getValue()) emit(v,pose,poly,cell.x()-camera.x,y,cell.z()-camera.z,color);
        }
        for(var p:pins) emit(v,pose,marker(p),-camera.x,y+.004,-camera.z,0xffffcd54);
        emit(v,pose,marker(cursor.point),-camera.x,y+.004,-camera.z,color);
        source.endBatch(type);
    }
    private static void emit(com.mojang.blaze3d.vertex.VertexConsumer v,PoseStack pose,List<Point> points,double dx,double y,double dz,int color) {
        for(int i=1;i+1<points.size();i+=2) for(int j=0;j<4;j++) {
            var p=points.get(j==0 ? 0 : Math.min(i+j-1,points.size()-1));
            v.addVertex(pose.last(),(float)(dx+p.x()),(float)y,(float)(dz+p.z())).setColor(color)
                    .setUv(.5f,.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(0,1,0);
        }
    }
}

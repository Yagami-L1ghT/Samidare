package com.l1ght.samidare.client;

import com.l1ght.samidare.tabletop.SurfaceActions;
import com.l1ght.samidare.tabletop.SurfacePackets.Action;
import com.l1ght.samidare.tabletop.SurfacePackets.Click;
import com.l1ght.samidare.tabletop.SurfacePiece;
import com.l1ght.samidare.tabletop.SurfaceTarget;
import com.l1ght.samidare.tabletop.Tabletop;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid="samidare", value=Dist.CLIENT)
public final class TabletopClient {
    private static boolean taking;
    @SubscribeEvent public static void release(ClientTickEvent.Post event) {
        if (taking && !Minecraft.getInstance().options.keyAttack.isDown()) taking=false;
    }
    @SubscribeEvent public static void input(InputEvent.InteractionKeyMappingTriggered event) {
        var mc=Minecraft.getInstance();
        if (event.isAttack() && taking) { event.setCanceled(true); event.setSwingHand(false); return; }
        if (!(mc.hitResult instanceof SurfaceTarget hit) || mc.player==null || mc.player.isSpectator()) return;
        event.setCanceled(true); event.setSwingHand(false);
        if (event.isPickBlock()) {
            if (mc.player.isCreative()) {
                var inventory=mc.player.getInventory(); inventory.addAndPickItem(SurfaceActions.item(hit.part.piece()));
                mc.gameMode.handleCreativeModeItemAdd(inventory.getSelectedItem(),36+inventory.getSelectedSlot());
            }
            return;
        }
        if (!event.isAttack() && !mc.player.getMainHandItem().isEmpty()) return;
        Action action=event.isAttack()?Action.TAKE:mc.player.isShiftKeyDown()?Action.ROTATE:Action.USE;
        taking=event.isAttack();
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new Click(hit.getBlockPos(),hit.revision,hit.part.index(),action,""));
        mc.player.swing(event.getHand());
    }
    @SubscribeEvent public static void outline(ExtractBlockOutlineRenderStateEvent event) {
        if (!(event.getHitResult() instanceof SurfaceTarget hit)) return;
        var origin = Vec3.atLowerCornerOf(hit.getBlockPos());
        var boxes = java.util.List.copyOf(hit.part.outline().toAabbs());
        event.addCustomRenderer((state, buffers, pose, translucent, world) -> {
            if (state.isTranslucent() != translucent) return true;
            var shift = origin.subtract(world.cameraRenderState.pos);
            var lines = buffers.getBuffer(net.minecraft.client.renderer.rendertype.RenderTypes.lines());
            for (var box : boxes) Lines261.box(pose,lines,box.move(shift).inflate(.001),.04f,.04f,.04f,.55f);
            return true;
        });
    }
    public static void open(Click msg) { Minecraft.getInstance().setScreen(new NumberEditor(msg)); }
    private static final class NumberEditor extends Screen {
        private final Click msg;
        private String value;
        NumberEditor(Click msg) {
            super(Component.translatable("tooltip.samidare.tabletop.edit")); this.msg=msg; value=msg.text();
        }
        @Override protected void init() {
            int cx=width/2,cy=height/2;
            var done=Button.builder(Component.translatable("gui.done"),b->save()).bounds(cx-90,cy+40,86,20).build();
            var input=new EditBox(font,cx-35,cy+10,70,20,title) {
                @Override public void insertText(String text) {
                    if (getValue().length()-getHighlighted().length()+text.length()<=2
                            && (text.isEmpty() || SurfacePiece.validNumber(text))) super.insertText(text);
                }
            };
            // Filter the whole proposed value; a pasted third digit is not silently truncated.
            input.setResponder(s->{ value=s; done.active=SurfacePiece.validNumber(s); });
            input.setValue(value); input.setHighlightPos(0);
            addRenderableWidget(input); setInitialFocus(input);
            addRenderableWidget(done);
            addRenderableWidget(Button.builder(Component.translatable("gui.cancel"),b->onClose()).bounds(cx+4,cy+40,86,20).build());
        }
        private void save() {
            if (!SurfacePiece.validNumber(value)) return;
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new Click(msg.pos(),msg.revision(),msg.index(),Action.EDIT,value)); onClose();
        }
        @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent key261) {
        int key = key261.key(), scan = key261.scancode(), mods = key261.modifiers();
            if (key==257 || key==335) { save(); return true; }
            return super.keyPressed(key261);
        }
        @Override public void extractRenderState(GuiGraphicsExtractor g,int x,int y,float partial) {
            super.extractRenderState(g,x,y,partial);
            g.centeredText(font,title,width/2,height/2-73,0xfff5efd9);
            if (SurfacePiece.validNumber(value)) {
                int i=value.length()==1?Integer.parseInt(value):10+Integer.parseInt(value);
                g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, Tabletop.key("textures/block/tabletop/number_faces.png"),width/2-36,height/2-51,72,54,
                        (i%16)*32+4,(i/16)*32+7,24,18,512,256);
            }
        }
        @Override public boolean isPauseScreen() { return false; }
    }
    private TabletopClient() {}
}

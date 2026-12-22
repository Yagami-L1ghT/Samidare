package com.l1ght.samidare.client;

import com.l1ght.samidare.court.CourtGeometry.Mode;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import static com.l1ght.samidare.client.CourtClient.*;

/** A small field notebook, using the same stock, buttons and type as the classroom editors. */
final class CourtScreen extends Screen {
    private int left,top,w;
    CourtScreen() { super(Component.translatable("block.samidare.school_track_lane_mark")); }
    private void key(int x,int y,int span,Component name,Runnable action,boolean active) {
        addRenderableWidget(new BoardPaper.Key(left+x,top+y,span,18,name,b->action.run()).selected(active));
    }
    private void step(int x,int y,int span,Component value,Runnable down,Runnable up) {
        key(x,y,18,Component.literal("−"),()->{down.run(); rebuildWidgets();},false);
        key(x+19,y,span-38,value,()->{up.run(); rebuildWidgets();},false);
        key(x+span-18,y,18,Component.literal("+"),()->{up.run(); rebuildWidgets();},false);
    }
    @Override protected void init() {
        w=Math.min(324,width-30); left=(width-w)/2; top=(height-174)/2+11;
        int col=(w-6)/3, half=(w-4)/2;
        for(Mode m:Mode.values()) {
            int index=m.ordinal();
            key(index%3*(col+3),index/3*21,col,label(m),()->{ if(mode!=m) choose(m); rebuildWidgets(); },mode==m);
        }
        boolean copy=mode==Mode.PARALLEL;
        if(copy) {
            step(0,77,half,text("gap",decimal(Math.abs(gap)/32d)),()->gap=Integer.signum(gap)*Math.max(8,Math.abs(gap)-8),()->gap=Integer.signum(gap)*Math.min(128,Math.abs(gap)+8));
            step(half+4,77,half,text("copies",copies),()->copies=Math.max(1,copies-1),()->copies=Math.min(8,copies+1));
            key(0,99,w,text(gap>0?"out":"in"),()->{gap=-gap; rebuildWidgets();},false);
        } else if(mode==Mode.LINE || mode==Mode.ARC || mode==Mode.CIRCLE) {
            step(0,77,half,text("width",CourtClient.width),()->CourtClient.width=Math.max(1,CourtClient.width-1),()->CourtClient.width=Math.min(8,CourtClient.width+1));
            key(half+4,77,half,text("snap",grid()),()->{ snap=switch(snap) {case 1 -> 8; case 8 -> 16; case 16 -> 32; default -> 1;}; rebuildWidgets();},false);
        }
        key(0,129,half,text("undo"),()->{undo();onClose();},false);
        key(half+4,129,half,CommonComponents.GUI_DONE,this::onClose,true);
    }
    @Override public void extractBackground(GuiGraphicsExtractor g,int mx,int my,float t) {
        super.extractBackground(g,mx,my,t);
        BoardPaper.clipboard(g,left-8,top-21,left+w+8,top+155);
        BoardPaper.heading(g,font,title,left,top-14,false);
        g.text(font,"S / 53",left+w-font.width("S / 53"),top-14,BoardPaper.SEAL,false);
        BoardPaper.proof(g,left,top+44,w,28);
        var instructions=text("help."+mode.name().toLowerCase(java.util.Locale.ROOT));
        g.textWithWordWrap(font,instructions,left+6,top+49,w-12,BoardPaper.INK);
        if(mode!=Mode.PARALLEL) g.textWithWordWrap(font,text(mode==Mode.PRESET || mode==Mode.ERASE ? "floors" : "controls"),left+2,top+103,w-4,BoardPaper.PENCIL);
    }
    @Override protected void extractMenuBackground(GuiGraphicsExtractor g) {}
    @Override public boolean isPauseScreen() { return false; }
}

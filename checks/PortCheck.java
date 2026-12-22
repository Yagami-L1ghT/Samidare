package com.l1ght.samidare.portcheck;

import com.l1ght.samidare.board.BoardStyle;
import com.l1ght.samidare.client.model.Quad261;
import com.l1ght.samidare.client.sra.MultipartRule;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.dispatch.multipart.MultiPartModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.neoforge.client.model.quad.BakedColors;
import net.neoforged.neoforge.client.model.quad.BakedNormals;
import org.joml.Vector3f;

/** No game bootstrap or rendering context. Use actual isolated port classes and the patched classes. */
public final class PortCheck {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }
    public static void main(String[] args) {
        var tag = new CompoundTag();
        var style = BoardStyle.DEFAULT.align(BoardStyle.RIGHT).typeface(BoardStyle.MINCHO).toggle(BoardStyle.BOLD).spacing(true,-2).spacing(false,5);
        style.save(tag);
        check(style.equals(BoardStyle.load(tag)));
        var out = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
        out.store(tag);
        var wire = out.buildResult();
        check(wire.getIntOr("layout",0) == style.bits());
        check(style.equals(BoardStyle.load(wire)));
        tag.putString("layout", "bad");
        check(BoardStyle.load(tag).equals(BoardStyle.DEFAULT));
        tag.putFloat("size",Float.NaN);
        check(BoardStyle.size(tag,.6f)==.6f);
        check(BoardStyle.clean("a\ud83d\udecb",2,true).equals("a"));
        System.out.println("PASS board style: root layout, negative spacing, invalid tag, nonfinite size, surrogate boundary");

        var rule = new MultipartRule(state -> true);
        var a = new MultiPartModel.Selector<>(rule,new String("same"));
        var b = new MultiPartModel.Selector<>(rule,a.model());
        var c = new MultiPartModel.Selector<>(rule,new String("same"));
        check(rule.share(a)==a && rule.share(b)==a && rule.share(c)==c);
        System.out.println("PASS selector identity: same reference shared, distinct equal object not shared");

        // Intentionally no atlas or render device: these handles are opaque to the vertex codec.
        var info = new BakedQuad.MaterialInfo(null,null,null,3,true,11,false);
        var q = new BakedQuad(new Vector3f(-.25f,1,0),new Vector3f(1,1,0),new Vector3f(1,0,0),new Vector3f(0,0,0),
                UVPair.pack(.125f,.875f),UVPair.pack(.9f,.125f),UVPair.pack(.3f,.7f),UVPair.pack(.625f,.375f),null,info,
                BakedNormals.of(11,22,33,44), BakedColors.of(0xff111122,0xff333344,0xff555566,0xff777788));
        int[] v=Quad261.unpack(q);
        var result=Quad261.bake(q,v,3,null,null,true,false);
        check(result.materialInfo().equals(info));
        for (int i=0;i<4;i++) {
            check(q.position(i).equals(result.position(i)) && q.packedUV(i)==result.packedUV(i));
            check(q.bakedColors().color(i)==result.bakedColors().color(i));
            check(q.bakedNormals().normal(i)==result.bakedNormals().normal(i));
        }
        v[0]=Float.floatToRawIntBits(.75f);
        var changed=Quad261.bake(q,v,-1,null,null,false,true);
        check(changed.position(0).x()==.75f && q.position(0).x()==-.25f && changed.materialInfo().ambientOcclusion());
        System.out.println("PASS quad codec: position, packed UV, tint, emission, AO, per-vertex normals/colours and independent edit");
    }
}

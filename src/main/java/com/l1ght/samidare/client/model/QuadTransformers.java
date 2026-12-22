package com.l1ght.samidare.client.model;

import java.util.List;
import com.mojang.math.Transformation;
import com.l1ght.samidare.client.model.SceneQuad;
import net.minecraft.core.Direction;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class QuadTransformers implements IQuadTransformer {
    private final Matrix4f matrix;
    private final Matrix3f normals;
    public QuadTransformers(Matrix4f matrix) {
        this.matrix = matrix;
        this.normals = matrix.normal(new Matrix3f());
    }
    public static QuadTransformers applying(Transformation pose) { return new QuadTransformers(pose.getMatrixCopy()); }
    public List<SceneQuad> process(List<SceneQuad> quads) { return quads.stream().map(this::process).toList(); }
    public SceneQuad process(SceneQuad quad) {
        int[] data = quad.getVertices().clone();
        var dir = quad.getDirection();
        var vec = new Vector3f();
        for (int i = 0; i < data.length; i += STRIDE) {
            vec.set(Float.intBitsToFloat(data[i]), Float.intBitsToFloat(data[i+1]), Float.intBitsToFloat(data[i+2]));
            matrix.transformPosition(vec);
            data[i] = Float.floatToRawIntBits(vec.x);
            data[i+1] = Float.floatToRawIntBits(vec.y);
            data[i+2] = Float.floatToRawIntBits(vec.z);
            int packed = data[i+NORMAL];
            if ((packed & 0xffffff) != 0) {
                normals.transform(vec.set((byte)packed, (byte)(packed >> 8), (byte)(packed >> 16))).normalize();
                data[i+NORMAL] = MeshBuilder4.packed(vec.x, vec.y, vec.z);
            }
        }
        normals.transform(vec.set(dir.getStepX(), dir.getStepY(), dir.getStepZ())).normalize();
        return new MeshQuad(data, quad.getTintIndex(), Direction.getApproximateNearest(vec.x, vec.y, vec.z), quad.getSprite(),
                quad.isShade(), MeshQuad.ambient(quad));
    }
}

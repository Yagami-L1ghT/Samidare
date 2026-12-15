package com.l1ght.samidare.client;

import com.google.gson.TypeAdapter;
import com.google.gson.annotations.JsonAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;
import java.io.IOException;
import java.util.Arrays;

/** Immutable after loading. Read the existing [atlas, [[x,y,z,u,v], ...]] format directly
 * into numeric buffers: the street catalogue lives for the entire client session. */
@JsonAdapter(PackedPolygons.Decoder.class)
final class PackedPolygons {
    static final int STRIDE = 5;
    private final int[] pages;
    private final int[] offsets;
    private final float[] points;

    private PackedPolygons(int[] pages, int[] offsets, float[] points) {
        this.pages = pages;
        this.offsets = offsets;
        this.points = points;
    }

    int size() { return pages.length; }
    int page(int face) { return pages[face]; }
    int vertices(int face) { return (offsets[face + 1] - offsets[face]) / STRIDE; }
    int start(int face) { return offsets[face]; }
    float get(int index) { return points[index]; }

    static final class Decoder extends TypeAdapter<PackedPolygons> {
        @Override public PackedPolygons read(JsonReader in) throws IOException {
            int[] pages = new int[16], offsets = new int[17];
            float[] points = new float[16 * 4 * STRIDE];
            int faces = 0, cursor = 0;
            in.beginArray();
            while (in.hasNext()) {
                if (faces == pages.length) {
                    pages = Arrays.copyOf(pages, faces * 2);
                    offsets = Arrays.copyOf(offsets, faces * 2 + 1);
                }
                in.beginArray();
                pages[faces] = in.nextInt();
                in.beginArray();
                while (in.hasNext()) {
                    in.beginArray();
                    if (cursor == points.length) points = Arrays.copyOf(points, cursor * 2);
                    for (int i = 0; i < STRIDE; ++i) points[cursor++] = Float.parseFloat(in.nextString());
                    in.endArray();
                }
                in.endArray();
                in.endArray();
                if (cursor - offsets[faces] < 3 * STRIDE) throw new IOException("Incomplete polygon at " + in.getPath());
                offsets[++faces] = cursor;
            }
            in.endArray();
            return new PackedPolygons(Arrays.copyOf(pages, faces), Arrays.copyOf(offsets, faces + 1),
                    Arrays.copyOf(points, cursor));
        }

        @Override public void write(JsonWriter out, PackedPolygons value) {
            throw new UnsupportedOperationException("Street assets are generated offline");
        }
    }
}

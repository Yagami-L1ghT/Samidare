package com.l1ght.samidare.client.sra;

/** Conservative client budgets. No shader setting, driver query or heap collection is forced. */
public final class RenderBudget {
    private RenderBudget() {}
    private static final long MIB = 1024L * 1024L;
    private static final long HEAP = Runtime.getRuntime().maxMemory();
    public static final int MASONRY_FACES = faceLimit(HEAP);
    public static final int TABLETOP_FACES = MASONRY_FACES * 2;
    // Bound retained generated faces, not visible detail. A miss rebakes the original geometry.
    public static final int URBAN_FACES = MASONRY_FACES * 6;
    public static final int REFLECTED_FACES_PER_AXIS = MASONRY_FACES;
    public static final int FLOOR_FACES = MASONRY_FACES * 4;

    static int faceLimit(long bytes) {
        return bytes <= 3584 * MIB ? 18_000 : bytes <= 6144 * MIB ? 36_000 : 60_000;
    }

    // Zooming in makes the same detail cover more pixels. Do not use a wide FOV
    // or slow frame as permission to simplify inside the selected full-detail radius.
    static int projectedRadius(int radius, int fov, boolean scope, boolean underPressure) {
        if (radius == 0) return 0;
        if (scope) return radius + 64;
        if (underPressure || fov >= 65) return radius;
        double ratio = Math.tan(Math.toRadians(35)) / Math.tan(Math.toRadians(Math.max(30, fov) * .5));
        int extra = 16 * (int)Math.round((ratio - 1) * radius / 16);
        return radius + Math.max(0, Math.min(64, extra));
    }

    static final class GraphicsPressure {
        private int low, recovered;
        private boolean limited;

        // GPU memory is a separate resource. Unknown or implausible values are not pressure.
        boolean observe(long freeKiB, long totalKiB) {
            if (totalKiB <= 0 || freeKiB < 0 || freeKiB > totalKiB) {
                low = recovered = 0;
                return limited = false;
            }
            low = freeKiB <= totalKiB * .08 ? Math.min(2, low + 1) : 0;
            recovered = freeKiB >= totalKiB * .20 ? Math.min(4, recovered + 1) : 0;
            if (low == 2) limited = true;
            if (recovered == 4) limited = false;
            return limited;
        }
    }

    public static final class Pressure {
        private int high, normal;
        private boolean limited;
        // Sample twice a second; avoid repeated changes for a single frame/GC spike.
        public boolean observe(long used, long max) {
            if (max <= 0) return limited;
            high = used >= max * .85 ? Math.min(4, high+1) : 0;
            normal = used <= max * .7 ? Math.min(12, normal+1) : 0;
            if (high == 4) limited = true;
            if (normal == 12) limited = false;
            return limited;
        }
        public boolean limited() { return limited; }
    }
}

package com.l1ght.samidare.client.sra;

import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.NVXGPUMemoryInfo;

/** Optional driver estimate. Never poll from mesh workers or per frame; no changes to texture packs. */
final class VideoMemory {
    private final RenderBudget.GraphicsPressure pressure = new RenderBudget.GraphicsPressure();
    private int freeKiB = -1, totalKiB = -1;
    private boolean unavailable, limited;

    boolean limited() { return limited; }

    void sample() {
        if (unavailable || !RenderSystem.isOnRenderThread()) return;
        try {
            if (!GL.getCapabilities().GL_NVX_gpu_memory_info) { unavailable = true; return; }
            if (totalKiB < 0) totalKiB = GL11.glGetInteger(NVXGPUMemoryInfo.GL_GPU_MEMORY_INFO_DEDICATED_VIDMEM_NVX);
            freeKiB = GL11.glGetInteger(NVXGPUMemoryInfo.GL_GPU_MEMORY_INFO_CURRENT_AVAILABLE_VIDMEM_NVX);
            limited = pressure.observe(freeKiB, totalKiB);
        } catch (RuntimeException | LinkageError unsupported) {
            unavailable = true;
            limited = false;
        }
    }
}

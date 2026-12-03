package com.optimizacion.cliente.calidad;

import com.mojang.blaze3d.platform.GlUtil;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;

/** Datos de la grafica. Solo llamar desde el hilo de render. Todo fallo devuelve valor neutro. */
public final class InfoGpu {
    private InfoGpu() {
    }

    public static String renderer() {
        try {
            String r = GlUtil.getRenderer();
            return r == null ? "" : r;
        } catch (Throwable t) {
            return "";
        }
    }

    /** VRAM dedicada en MB, o -1 si no se puede saber. */
    public static long vramMb() {
        try {
            var caps = GL.getCapabilities();
            if (caps.GL_NVX_gpu_memory_info) {
                return GL11.glGetInteger(0x9048) / 1024L;
            }
            if (caps.GL_ATI_meminfo) {
                int[] info = new int[4];
                GL11.glGetIntegerv(0x87FC, info);
                return info[0] / 1024L;
            }
        } catch (Throwable ignorado) {
            // sin datos de VRAM
        }
        return -1;
    }
}

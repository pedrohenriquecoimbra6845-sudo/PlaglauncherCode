/*
 * Plag Launcher
 * Based on the GPU identification approach in Cryogenic Launcher.
 * Copyright (C) 2026 RussoViller and contributors.
 * Licensed under the GNU General Public License, version 3 or later.
 */
package com.movtery.zalithlauncher.utils.device

import android.content.Context
import android.os.Build
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import java.io.File

/** Reads the active EGL renderer without changing Android's selected graphics driver. */
object DeviceGpuInfo {
    data class Info(
        val renderer: String,
        val vendor: String,
        val isMali: Boolean,
        val soc: String = "",
        val hardware: String = ""
    )
    @Volatile private var cached: Info? = null

    fun isMaliDetected(): Boolean = cached?.isMali == true

    fun detect(context: Context): Info {
        cached?.let { return it }
        val result = runCatching { queryEglRenderer() }.getOrNull()?.let { (renderer, vendor) ->
            Info(
                renderer = renderer,
                vendor = vendor,
                isMali = renderer.contains("mali", true) ||
                    (vendor.contains("arm", true) && renderer.contains("gpu", true)),
                soc = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL.orEmpty() else "",
                hardware = Build.HARDWARE.orEmpty()
            )
        } ?: Info("", "", false,
            if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL.orEmpty() else "",
            Build.HARDWARE.orEmpty())
        synchronized(this) {
            if (cached == null) cached = result
            return cached!!
        }
    }


    /**
     * Cryogenic-style heterogeneous CPU discovery. This is diagnostic only: pinning an unknown
     * JVM thread can reduce performance or conflict with Android's scheduler policy.
     */
    fun cpuTopology(): String {
        val cpus = runCatching {
            File("/sys/devices/system/cpu").listFiles().orEmpty().mapNotNull { dir ->
                val id = Regex("^cpu(\\d+)$").matchEntire(dir.name)?.groupValues?.get(1)?.toIntOrNull()
                    ?: return@mapNotNull null
                val capacity = readLong(File(dir, "cpu_capacity"))
                val frequency = readLong(File(dir, "cpufreq/cpuinfo_max_freq"))
                Triple(id, capacity, frequency)
            }.sortedBy { it.first }
        }.getOrDefault(emptyList())
        if (cpus.isEmpty()) return "unavailable"
        val capacities = cpus.mapNotNull { it.second }.distinct().sorted()
        val fastCount = if (capacities.size > 1) {
            cpus.count { it.second == capacities.last() }
        } else {
            val frequencies = cpus.mapNotNull { it.third }.distinct().sorted()
            if (frequencies.size > 1) cpus.count { it.third == frequencies.last() } else cpus.size
        }
        val method = if (cpus.any { it.second != null }) "capacity" else "max-frequency/fallback"
        return "${cpus.size} cores; ${fastCount} higher-capacity; detection=$method"
    }

    private fun readLong(file: File): Long? =
        runCatching { file.readText().trim().toLongOrNull() }.getOrNull()

    private fun queryEglRenderer(): Pair<String, String>? {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (display == EGL14.EGL_NO_DISPLAY) return null
        val versions = IntArray(2)
        if (!EGL14.eglInitialize(display, versions, 0, versions, 1)) return null
        var surface = EGL14.EGL_NO_SURFACE
        var eglContext = EGL14.EGL_NO_CONTEXT
        try {
            val configs = arrayOfNulls<EGLConfig>(1)
            val count = IntArray(1)
            val attrs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE
            )
            if (!EGL14.eglChooseConfig(display, attrs, 0, configs, 0, 1, count, 0) ||
                count[0] == 0 || configs[0] == null) return null
            eglContext = EGL14.eglCreateContext(
                display, configs[0], EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0
            )
            if (eglContext == EGL14.EGL_NO_CONTEXT) return null
            surface = EGL14.eglCreatePbufferSurface(
                display, configs[0],
                intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0
            )
            if (surface == EGL14.EGL_NO_SURFACE ||
                !EGL14.eglMakeCurrent(display, surface, surface, eglContext)) return null
            return GLES20.glGetString(GLES20.GL_RENDERER).orEmpty() to
                GLES20.glGetString(GLES20.GL_VENDOR).orEmpty()
        } finally {
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
            if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, eglContext)
        }
    }
}

#include <jni.h>
#include <assert.h>
#include <dlfcn.h>

#include <stdbool.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <sys/types.h>
#include <unistd.h>

#include <EGL/egl.h>
#include <GL/osmesa.h>
#include "ctxbridges/egl_loader.h"
#include "ctxbridges/osmesa_loader.h"
#include "ctxbridges/renderer_config.h"
#include "ctxbridges/virgl_bridge.h"
#include "driver_helper/nsbypass.h"

#ifdef GLES_TEST
#include <GLES2/gl2.h>
#endif

#include <android/native_window.h>
#include <android/native_window_jni.h>
#include <android/rect.h>
#include <string.h>
#include <environ/environ.h>
#include <android/dlext.h>
#include <time.h>
#include <errno.h>
#include "utils.h"
#include "ctxbridges/bridge_tbl.h"
#include "ctxbridges/osm_bridge.h"

#define GLFW_CLIENT_API 0x22001
/* Consider GLFW_NO_API as Vulkan API */
#define GLFW_NO_API 0
#define GLFW_OPENGL_API 0x30001

// This means that the function is an external API and that it will be used
#define EXTERNAL_API __attribute__((used))
// This means that you are forced to have this function/variable for ABI compatibility
#define ABI_COMPAT __attribute__((unused))

EGLConfig config;
struct PotatoBridge potatoBridge;

// MC 最近一次请求的交换间隔；-1 表示尚未请求
static int lastSwapInterval = -1;

void* loadTurnipVulkan(const char* driver_path, const char* native_dir, const char* cache_dir);
void calculateFPS();

extern void updateMonitorSize(int width, int height);
extern jboolean ensureGlfwNativeBridgeInitialized(JNIEnv *env);

EXTERNAL_API void pojavTerminate() {
    printf("EGLBridge: Terminating\n");

    switch (pojav_environ->config_renderer) {
        case RENDERER_GL4ES: {
            EGLBoolean (*terminate_make_current)(EGLDisplay, EGLSurface, EGLSurface, EGLContext) =
                    sfpew_eglMakeCurrent_p != NULL ? sfpew_eglMakeCurrent_p : eglMakeCurrent_p;
            terminate_make_current(potatoBridge.eglDisplay, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
            eglDestroySurface_p(potatoBridge.eglDisplay, potatoBridge.eglSurface);
            EGLBoolean (*terminate_destroy_context)(EGLDisplay, EGLContext) =
                    sfpew_eglDestroyContext_p != NULL ? sfpew_eglDestroyContext_p : eglDestroyContext_p;
            terminate_destroy_context(potatoBridge.eglDisplay, potatoBridge.eglContext);
            eglTerminate_p(potatoBridge.eglDisplay);
            eglReleaseThread_p();

            potatoBridge.eglContext = EGL_NO_CONTEXT;
            potatoBridge.eglDisplay = EGL_NO_DISPLAY;
            potatoBridge.eglSurface = EGL_NO_SURFACE;
        } break;

            //case RENDERER_VIRGL:
        case RENDERER_VK_ZINK: {
            // Nothing to do here
        } break;
    }
}

static void plag_stall_stamp(char *out, size_t size, long *millis);

/* Plag Launcher: a line in the log every time the window of the game is made or taken away. If the terrain of the world
 * vanishes while the player stands still, this tells whether the surface of the game was recreated at that moment. */
static void plag_surface_log(const char *what) {
    char stamp[32];
    long millis;
    plag_stall_stamp(stamp, sizeof(stamp), &millis);
    fprintf(stderr, "[PlagSurface] %s.%03ld %s\n", stamp, millis, what);
}

JNIEXPORT void JNICALL Java_com_movtery_zalithlauncher_bridge_ZLBridge_setupBridgeWindow(JNIEnv* env, ABI_COMPAT jclass clazz, jobject surface) {
    // 首个窗口由 pojavInit 应用交换间隔；此处处理窗口重建（旋转、分屏等）：
    // 生产者状态会随新窗口重置，若不重新应用，MC 不会再次发起交换间隔调用，帧率会退回锁定在屏幕刷新率
    bool windowRecreated = pojav_environ->pojavWindow != NULL;
    plag_surface_log(windowRecreated ? "window of the game RECREATED (new surface)" : "window of the game created");
    pojav_environ->pojavWindow = ANativeWindow_fromSurface(env, surface);
    if (windowRecreated && pojav_environ->config_renderer != RENDERER_VULKAN) {
        if (lastSwapInterval >= 0) setNativeWindowSwapInterval(pojav_environ->pojavWindow, lastSwapInterval);
        else if (!getenv("POJAV_VSYNC_IN_ZINK")) setNativeWindowSwapInterval(pojav_environ->pojavWindow, 0);
    }
    if (br_setup_window) br_setup_window();
}

JNIEXPORT void JNICALL
Java_com_movtery_zalithlauncher_bridge_ZLBridge_releaseBridgeWindow(ABI_COMPAT JNIEnv *env, ABI_COMPAT jclass clazz) {
    plag_surface_log("window of the game released");
    ANativeWindow_release(pojav_environ->pojavWindow);
}

EXTERNAL_API void* pojavGetCurrentContext() {
    if (pojav_environ->config_renderer == RENDERER_VIRGL)
        return virglGetCurrentContext();

    return br_get_current();
}

static void set_vulkan_ptr(void* ptr) {
    char envval[64];
    sprintf(envval, "%"PRIxPTR, (uintptr_t)ptr);
    setenv("VULKAN_PTR", envval, 1);
}

void load_vulkan() {
    const char* zinkPreferSystemDriver = getenv("POJAV_ZINK_PREFER_SYSTEM_DRIVER");
    int deviceApiLevel = android_get_device_api_level();
    if (zinkPreferSystemDriver == NULL && deviceApiLevel >= 28) {
#ifdef ADRENO_POSSIBLE
        const char* native_dir = getenv("DRIVER_PATH");
        const char* cache_dir = getenv("TMPDIR");

        void* result = loadTurnipVulkan(NULL, native_dir, cache_dir);
        if (result != NULL)
        {
            printf("AdrenoSupp: Loaded Turnip, loader address: %p\n", result);
            set_vulkan_ptr(result);
            return;
        }
#endif
    }

    printf("OSMDroid: Loading Vulkan regularly...\n");
    void* vulkanPtr = dlopen("libvulkan.so", RTLD_LAZY | RTLD_LOCAL);
    printf("OSMDroid: Loaded Vulkan, ptr=%p\n", vulkanPtr);
    set_vulkan_ptr(vulkanPtr);
}

int pojavInitOpenGL() {
    const char *renderer = getenv("POJAV_RENDERER");

    if (!strncmp("opengles", renderer, 8))
    {
        pojav_environ->config_renderer = RENDERER_GL4ES;
        if (!strcmp(renderer, "opengles3_desktopgl_zink_kopper")) {
            load_vulkan();
            setenv("GALLIUM_DRIVER", "zink", 1);
            setenv("MESA_ANDROID_NO_KMS_SWRAST", "1", 1);
        }
        set_gl_bridge_tbl();
    }

    if (!strcmp(renderer, "custom_gallium"))
    {
        pojav_environ->config_renderer = RENDERER_VK_ZINK;
        load_vulkan();
        set_osm_bridge_tbl();
    }

    if (!strcmp(renderer, "vulkan_zink"))
    {
        pojav_environ->config_renderer = RENDERER_VK_ZINK;
        load_vulkan();
        setenv("GALLIUM_DRIVER", "zink", 1);
        set_osm_bridge_tbl();
    }

    if (!strcmp(renderer, "gallium_freedreno"))
    {
        pojav_environ->config_renderer = RENDERER_VK_ZINK;
        load_vulkan();
        setenv("MESA_LOADER_DRIVER_OVERRIDE", "kgsl", 1);
        setenv("GALLIUM_DRIVER", "freedreno", 1);
        set_osm_bridge_tbl();
    }

    if (!strcmp(renderer, "gallium_panfrost"))
    {
        pojav_environ->config_renderer = RENDERER_VK_ZINK;
        setenv("GALLIUM_DRIVER", "panfrost", 1);
        setenv("MESA_DISK_CACHE_SINGLE_FILE", "1", 1);
        set_osm_bridge_tbl();
    }

    if (!strcmp(renderer, "gallium_virgl"))
    {
        pojav_environ->config_renderer = RENDERER_VIRGL;
        setenv("GALLIUM_DRIVER", "virpipe", 1);
        setenv("OSMESA_NO_FLUSH_FRONTBUFFER", "1", false);
        setenv("MESA_GL_VERSION_OVERRIDE", "4.3", 1);
        setenv("MESA_GLSL_VERSION_OVERRIDE", "430", 1);
        if (!strcmp(getenv("OSMESA_NO_FLUSH_FRONTBUFFER"), "1"))
            printf("VirGL: OSMesa buffer flush is DISABLED!\n");
        loadSymbolsVirGL();
        virglInit();
        return 0;
    }

    if (br_init()) br_setup_window();

    return 0;
}

// 获取当前线程的 JNIEnv（未附着则先 Attach，不 Detach，保留渲染线程的附着状态）
static JNIEnv *get_attached_env_for_renderer(JavaVM *jvm) {
    JNIEnv *jvm_env = NULL;
    jint env_result = (*jvm)->GetEnv(jvm, (void **) &jvm_env, JNI_VERSION_1_4);
    if (env_result == JNI_EDETACHED) {
        env_result = (*jvm)->AttachCurrentThread(jvm, &jvm_env, NULL);
    }
    if (env_result != JNI_OK) {
        printf("get_attached_env failed: %i\n", env_result);
        return NULL;
    }
    return jvm_env;
}

void plag_affinity_mark_render_thread(void);

EXTERNAL_API int pojavInit() {
    // Plag: identifica a thread GLFW/renderização para a política MAX do Cryogenic.
    plag_affinity_mark_render_thread();
    pojav_environ->glfwThreadVmEnv = get_attached_env_for_renderer(pojav_environ->runtimeJavaVMPtr);
    if (pojav_environ->glfwThreadVmEnv == NULL) {
        printf("Failed to attach Java-side JNIEnv to GLFW thread\n");
        return 0;
    }
    // 桥初始化可能在其它线程上先行失败，此处于渲染线程兜底重试
    if (!ensureGlfwNativeBridgeInitialized(pojav_environ->glfwThreadVmEnv)) {
        printf("pojavInit: GLFW bridge is not initialized\n");
        return 0;
    }
    ANativeWindow_acquire(pojav_environ->pojavWindow);
    pojav_environ->savedWidth = ANativeWindow_getWidth(pojav_environ->pojavWindow);
    pojav_environ->savedHeight = ANativeWindow_getHeight(pojav_environ->pojavWindow);
    ANativeWindow_setBuffersGeometry(pojav_environ->pojavWindow,pojav_environ->savedWidth,pojav_environ->savedHeight,AHARDWAREBUFFER_FORMAT_R8G8B8X8_UNORM);
    updateMonitorSize(pojav_environ->savedWidth, pojav_environ->savedHeight);
    pojavInitOpenGL();
    // 垂直同步开关关闭时主动切入异步模式，解除帧率对屏幕刷新率的锁定；开启时交由 MC 的交换间隔调用决定
    if (pojav_environ->config_renderer != RENDERER_VULKAN && !getenv("POJAV_VSYNC_IN_ZINK")) {
        setNativeWindowSwapInterval(pojav_environ->pojavWindow, 0);
    }
    return 1;
}

EXTERNAL_API void pojavSetWindowHint(int hint, int value) {
    if (hint != GLFW_CLIENT_API) return;
    switch (value) {
        case GLFW_NO_API:
            pojav_environ->config_renderer = RENDERER_VULKAN;
            /* Nothing to do: initialization is handled in Java-side */
            // pojavInitVulkan();
            break;
        case GLFW_OPENGL_API: {
            const char *renderer = getenv("POJAV_RENDERER");
            if (!strncmp("opengles", renderer, 8)) {
                pojav_environ->config_renderer = RENDERER_GL4ES;
            } else if (!strcmp(renderer, "vulkan_zink")) {
                pojav_environ->config_renderer = RENDERER_VK_ZINK;
            }
            /* Nothing to do: initialization is called in pojavCreateContext */
            // pojavInitOpenGL();
            break;
        }
        default:
            printf("GLFW: Unimplemented API 0x%x\n", value);
            abort();
    }
}

/*
 * Tokito Launcher: frame limiter of the launcher (the optimization modes use it instead of changing the
 * options of the game). The limit is set from Java (ZLBridge.setFpsLimit) and can change at any moment.
 * 0 means no limit. A frame that is late by more than 3 frames (for example while a chunk loads) does not
 * make the next ones run faster to catch up.
 */
static volatile int g_fpsLimit = 0;
static long long g_nextFrameNs = 0;

static long long tokito_now_ns(void) {
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return (long long) ts.tv_sec * 1000000000LL + ts.tv_nsec;
}

static void tokito_pace_frame(void) {
    int limit = g_fpsLimit;
    if (limit <= 0) {
        g_nextFrameNs = 0;
        return;
    }
    long long interval = 1000000000LL / limit;
    long long now = tokito_now_ns();
    if (g_nextFrameNs == 0 || now - g_nextFrameNs > interval * 3 || g_nextFrameNs - now > interval * 4) {
        g_nextFrameNs = now;
    }
    g_nextFrameNs += interval;
    if (g_nextFrameNs > now) {
        struct timespec ts;
        ts.tv_sec = (time_t) (g_nextFrameNs / 1000000000LL);
        ts.tv_nsec = (long) (g_nextFrameNs % 1000000000LL);
        while (clock_nanosleep(CLOCK_MONOTONIC, TIMER_ABSTIME, &ts, NULL) == EINTR) {
        }
    }
}

/*
 * Plag Launcher: stall log. It only runs when the environment has PLAG_STALL_LOG (the launcher sets it when the switch
 * "Registrar travadas no log do jogo" is on), so with the switch off the render loop does not even read the clock.
 *
 * - Every gap of 400 ms or more between two frames is written with the time of day. At most 20 of these lines per 10 seconds:
 *   in a very bad moment the log itself would take time from a game that is already stuck, so the rest is only counted.
 * - Every 10 seconds in which a frame took 50 ms or more there is ONE summary line: frames and FPS, the worst frame and how many
 *   frames took 50+, 100+ and 400+ ms. These are the small hitches that the eye sees as "the camera stutters" and that are
 *   too short for the 400 ms lines. A window without a hitch writes nothing.
 * - A gap of 30 seconds or more is the game that was paused (the app went to the background), not a stall: it is not counted.
 *
 * The pauses of the garbage collector of Java are written with the same kind of time (see OptimizationProfile), so a freeze
 * can be matched with what caused it.
 */
#define PLAG_STALL_LINE_MS 400LL
#define PLAG_STALL_HITCH_MS 50LL
#define PLAG_STALL_PAUSE_MS 30000LL
#define PLAG_STALL_WINDOW_NS 10000000000LL
#define PLAG_STALL_LINES_PER_WINDOW 20

static int g_stallLog = -1;
static long long g_lastSwapNs = 0;
static long long g_winStartNs = 0;
static long long g_winWorstMs = 0;
static int g_winFrames = 0, g_win50 = 0, g_win100 = 0, g_win400 = 0, g_winLines = 0, g_winMuted = 0;

static void plag_stall_stamp(char *out, size_t size, long *millis) {
    struct timespec wall;
    struct tm local;
    clock_gettime(CLOCK_REALTIME, &wall);
    localtime_r(&wall.tv_sec, &local);
    strftime(out, size, "%Y-%m-%dT%H:%M:%S", &local);
    *millis = wall.tv_nsec / 1000000L;
}

static void plag_stall_reset_window(long long startNs) {
    g_winStartNs = startNs;
    g_winWorstMs = 0;
    g_winFrames = g_win50 = g_win100 = g_win400 = g_winLines = g_winMuted = 0;
}

static void plag_stall_summary(long long nowNs) {
    if (g_win50 > 0 || g_winMuted > 0) {
        char stamp[32];
        long millis;
        long long spanMs = (nowNs - g_winStartNs) / 1000000LL;
        if (spanMs < 1) spanMs = 1;
        plag_stall_stamp(stamp, sizeof(stamp), &millis);
        fprintf(stderr, "[PlagStall] %s.%03ld last %lld s: %d frames (%lld FPS), worst frame %lld ms, "
                        "frames of 50 ms or more: %d, of 100 ms or more: %d, of 400 ms or more: %d%s\n",
                stamp, millis, spanMs / 1000LL, g_winFrames, g_winFrames * 1000LL / spanMs, g_winWorstMs,
                g_win50, g_win100, g_win400,
                g_winMuted > 0 ? " (some 400 ms lines were not written, to keep the log light)" : "");
    }
    plag_stall_reset_window(nowNs);
}

static void plag_check_stall(void) {
    if (g_stallLog < 0) g_stallLog = getenv("PLAG_STALL_LOG") != NULL ? 1 : 0;
    if (!g_stallLog) return;
    long long now = tokito_now_ns();
    if (g_lastSwapNs != 0) {
        long long gapMs = (now - g_lastSwapNs) / 1000000LL;
        if (gapMs >= PLAG_STALL_PAUSE_MS) {
            //the game was paused: start again, and do not count this gap
            plag_stall_reset_window(now);
        } else {
            if (g_winStartNs == 0) g_winStartNs = g_lastSwapNs;
            g_winFrames++;
            if (gapMs > g_winWorstMs) g_winWorstMs = gapMs;
            if (gapMs >= PLAG_STALL_HITCH_MS) g_win50++;
            if (gapMs >= 100) g_win100++;
            if (gapMs >= PLAG_STALL_LINE_MS) {
                g_win400++;
                if (g_winLines < PLAG_STALL_LINES_PER_WINDOW) {
                    char stamp[32];
                    long millis;
                    g_winLines++;
                    plag_stall_stamp(stamp, sizeof(stamp), &millis);
                    fprintf(stderr, "[PlagStall] %s.%03ld the game stayed %lld ms without showing a frame\n",
                            stamp, millis, gapMs);
                } else {
                    g_winMuted++;
                }
            }
            if (now - g_winStartNs >= PLAG_STALL_WINDOW_NS) plag_stall_summary(now);
        }
    }
    g_lastSwapNs = now;
}

/*
 * Plag Launcher: stutter statistics for the button "Registrar travadas" of the in-game Performance menu (see AntiStutter).
 * They do not need the log: Java turns them on for a few seconds and reads them back. While they are off, the render loop does
 * not even read the clock for them.
 *
 * A hitch is a frame that is much longer than the frames around it (more than 1.8 times the running average plus 4 ms, and
 * at least 20 ms), so the count means the same at 30, 60 or 120 FPS. Hitch frames do not enter the average. "Lost" is the time
 * that the hitches took above the normal frame time. A gap of 2 s or more is a world that loads or an app that was paused:
 * it is not a sample.
 */
static volatile int g_statsOn = 0;
static long long g_stLastNs = 0;
static double g_stEmaMs = 0.0;
static volatile long long g_stFrames = 0, g_stHitches = 0, g_stOver50 = 0, g_stLostUs = 0, g_stWorstUs = 0, g_stTotalUs = 0;

static void plag_stats_frame(void) {
    if (!g_statsOn) {
        g_stLastNs = 0;
        return;
    }
    long long now = tokito_now_ns();
    if (g_stLastNs != 0) {
        long long gapUs = (now - g_stLastNs) / 1000LL;
        if (gapUs <= 0 || gapUs >= 2000000LL) {
            g_stEmaMs = 0.0;
        } else {
            double gapMs = (double) gapUs / 1000.0;
            if (g_stEmaMs <= 0.0) g_stEmaMs = gapMs;
            if (gapMs >= 20.0 && gapMs > g_stEmaMs * 1.8 + 4.0) {
                g_stHitches++;
                g_stLostUs += (long long) ((gapMs - g_stEmaMs) * 1000.0);
            } else {
                g_stEmaMs += (gapMs - g_stEmaMs) * 0.05;
            }
            if (gapMs >= 50.0) g_stOver50++;
            if (gapUs > g_stWorstUs) g_stWorstUs = gapUs;
            g_stFrames++;
            g_stTotalUs += gapUs;
        }
    }
    g_stLastNs = now;
}

/** Starts (on = true, from zero) or stops the stutter statistics */
JNIEXPORT void JNICALL Java_com_movtery_zalithlauncher_bridge_ZLBridge_setStallStats(JNIEnv* env, ABI_COMPAT jclass clazz, jboolean on) {
    g_stFrames = g_stHitches = g_stOver50 = g_stLostUs = g_stWorstUs = g_stTotalUs = 0;
    g_stEmaMs = 0.0;
    g_stLastNs = 0;
    g_statsOn = on ? 1 : 0;
}

/** frames, hitches, ms lost to hitches, worst frame in ms, total ms of the frames counted, frames of 50 ms or more */
JNIEXPORT jlongArray JNICALL Java_com_movtery_zalithlauncher_bridge_ZLBridge_stallStats(JNIEnv* env, ABI_COMPAT jclass clazz) {
    jlong values[6];
    values[0] = (jlong) g_stFrames;
    values[1] = (jlong) g_stHitches;
    values[2] = (jlong) (g_stLostUs / 1000LL);
    values[3] = (jlong) (g_stWorstUs / 1000LL);
    values[4] = (jlong) (g_stTotalUs / 1000LL);
    values[5] = (jlong) g_stOver50;
    jlongArray out = (*env)->NewLongArray(env, 6);
    if (out != NULL) (*env)->SetLongArrayRegion(env, out, 0, 6, values);
    return out;
}

JNIEXPORT void JNICALL Java_com_movtery_zalithlauncher_bridge_ZLBridge_setFpsLimit(JNIEnv* env, ABI_COMPAT jclass clazz, jint limit) {
    g_fpsLimit = limit < 0 ? 0 : limit;
}

/*
 * Plag Launcher: how many frames the game has shown since it started. It is always counted (one add per frame, no clock read),
 * so FpsStabilizer can read the real FPS of the last quarter of a second instead of waiting for the one-second counter.
 */
static volatile long long g_frameCount = 0;

JNIEXPORT jlong JNICALL Java_com_movtery_zalithlauncher_bridge_ZLBridge_frameCount(JNIEnv* env, ABI_COMPAT jclass clazz) {
    return (jlong) g_frameCount;
}

EXTERNAL_API void pojavSwapBuffers() {
    g_frameCount++;
    plag_check_stall();
    plag_stats_frame();
    calculateFPS();

    if (pojav_environ->config_renderer == RENDERER_VK_ZINK
     || pojav_environ->config_renderer == RENDERER_GL4ES)
    {
        br_swap_buffers();
    }

    if (pojav_environ->config_renderer == RENDERER_VIRGL)
    {
        virglSwapBuffers();
    }

    // Plag: do not add a second frame synchronizer on the Minecraft render loop.
    // Let the game's own frame limiter and the selected renderer control presentation.
}

EXTERNAL_API void pojavMakeCurrent(void* window) {
    if (pojav_environ->config_renderer == RENDERER_VK_ZINK
     || pojav_environ->config_renderer == RENDERER_GL4ES)
    {
        br_make_current((basic_render_window_t*)window);
    }

    if (pojav_environ->config_renderer == RENDERER_VIRGL)
    {
        virglMakeCurrent(window);
    }

}

EXTERNAL_API void* pojavCreateContext(void* contextSrc) {
    if (pojav_environ->config_renderer == RENDERER_VULKAN)
        return (void *) pojav_environ->pojavWindow;

    if (pojav_environ->config_renderer == RENDERER_VIRGL)
        return virglCreateContext(contextSrc);

    return br_init_context((basic_render_window_t*)contextSrc);
}

void* maybe_load_vulkan() {
    // We use the env var because
    // 1. it's easier to do that
    // 2. it won't break if something will try to load vulkan and osmesa simultaneously
    if(getenv("VULKAN_PTR") == NULL) load_vulkan();
    return (void*) strtoul(getenv("VULKAN_PTR"), NULL, 0x10);
}

static int frameCount = 0;
static int fps = 0;
static time_t lastTime = 0;

void calculateFPS() {
    frameCount++;
    time_t currentTime = time(NULL);

    if (currentTime != lastTime) {
        lastTime = currentTime;
        fps = frameCount;
        frameCount = 0;
    }

    if (!pojav_environ->hasGraphicOutput && pojav_environ->dalvikJavaVMPtr && pojav_environ->bridgeClazz && pojav_environ->method_onGraphicOutput) {
        pojav_environ->hasGraphicOutput = true;

        JNIEnv *dalvikEnv = NULL;
        jboolean detachedBefore = (*pojav_environ->dalvikJavaVMPtr)->GetEnv(pojav_environ->dalvikJavaVMPtr, (void **) &dalvikEnv, JNI_VERSION_1_4) == JNI_EDETACHED;
        if (detachedBefore) {
            (*pojav_environ->dalvikJavaVMPtr)->AttachCurrentThread(pojav_environ->dalvikJavaVMPtr, &dalvikEnv, NULL);
        }
        if (dalvikEnv != NULL) {
            (*dalvikEnv)->CallStaticVoidMethod(dalvikEnv, pojav_environ->bridgeClazz, pojav_environ->method_onGraphicOutput);
            if (detachedBefore) {
                (*pojav_environ->dalvikJavaVMPtr)->DetachCurrentThread(pojav_environ->dalvikJavaVMPtr);
            }
        }
    }
}

EXTERNAL_API JNIEXPORT void JNICALL
Java_org_lwjgl_vulkan_VK_updateFps(ABI_COMPAT JNIEnv *env, ABI_COMPAT jclass thiz) {
    calculateFPS();
}

EXTERNAL_API JNIEXPORT jint JNICALL
Java_org_lwjgl_glfw_CallbackBridge_getCurrentFps(JNIEnv *env, jclass clazz) {
    return fps;
}

EXTERNAL_API JNIEXPORT jlong JNICALL
Java_org_lwjgl_vulkan_VK_getVulkanDriverHandle(ABI_COMPAT JNIEnv *env, ABI_COMPAT jclass thiz) {
    printf("EGLBridge: LWJGL-side Vulkan loader requested the Vulkan handle\n");
    return (jlong) maybe_load_vulkan();
}

EXTERNAL_API void pojavSwapInterval(int interval) {
    // Plag: do not let a menu/inventory swap interval impose an artificial FPS ceiling.
    // The Minecraft option remains untouched; only the native presentation interval is uncapped.
    (void) interval;
    lastSwapInterval = 0;

    if (pojav_environ->config_renderer == RENDERER_VK_ZINK
     || pojav_environ->config_renderer == RENDERER_GL4ES)
    {
        br_swap_interval(0);
    }

    if (pojav_environ->config_renderer == RENDERER_VIRGL)
    {
        virglSwapInterval(0);
    }

}


package com.nuvio.tv.ui.components

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log

internal object LaunchAnimationGpu {

    private const val TAG = "LaunchAnimationGpu"
    private const val PREFERENCES = "launch_animation"
    private const val KEY_SURFACE_STARTED = "surface_started"
    private const val KEY_SURFACE_CRASHED = "surface_crashed"
    private const val SIGKILL = 9
    private const val FINISH_DELAY_MS = 1_500L
    /** NuvioTV fork: false keeps the surface splash on every device (see [surfaceSupported]). */
    private const val FORK_WINDOW_FALLBACK_BY_DEVICE = false
    private val UtgardRenderer = Regex("""Mali-[234]\d0""", RegexOption.IGNORE_CASE)
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
    private var pendingFinish: Runnable? = null

    @Volatile
    private var surfaceSupported: Boolean? = null

    fun surfaceSupported(context: Context): Boolean = surfaceSupported ?: run {
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        if (preferences.getBoolean(KEY_SURFACE_STARTED, false)) {
            val crashed = lastExitWasNativeCrash(context)
            preferences.edit().putBoolean(KEY_SURFACE_CRASHED, crashed).putBoolean(KEY_SURFACE_STARTED, false).apply()
        }
        val supported = if (preferences.getBoolean(KEY_SURFACE_CRASHED, false)) {
            Log.i(TAG, "surface=false after a crash during the surface splash")
            false
        } else if (!FORK_WINDOW_FALLBACK_BY_DEVICE) {
            // NuvioTV fork: the window splash runs on the main thread, which app start keeps busy for
            // seconds on a Mi Box (Android 9, Mali-450), so the animation froze on its first frame.
            // The surface splash (own thread) ran fine there in build 49; the crash fallback above
            // still switches to the window if a device ever crashes in it.
            Log.i(TAG, "fork surface=true")
            true
        } else if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            Log.i(TAG, "sdk=${Build.VERSION.SDK_INT} surface=false")
            false
        } else {
            val renderer = renderer()
            (renderer != null && !UtgardRenderer.containsMatchIn(renderer)).also {
                Log.i(TAG, "renderer=$renderer surface=$it")
            }
        }
        surfaceSupported = supported
        supported
    }

    fun markSurfaceStarted(context: Context) {
        pendingFinish?.let(mainHandler::removeCallbacks)
        pendingFinish = null
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit().putBoolean(KEY_SURFACE_STARTED, true).apply()
    }

    fun markSurfaceFinished(context: Context) {
        val finish = Runnable {
            pendingFinish = null
            context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit().putBoolean(KEY_SURFACE_STARTED, false).apply()
        }
        pendingFinish = finish
        mainHandler.postDelayed(finish, FINISH_DELAY_MS)
    }

    private fun lastExitWasNativeCrash(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return true
        val manager = context.getSystemService(ActivityManager::class.java) ?: return true
        val exit = runCatching { manager.getHistoricalProcessExitReasons(null, 0, 1) }.getOrNull()?.firstOrNull() ?: return true
        Log.i(TAG, "unfinished surface splash, exit reason=${exit.reason} status=${exit.status}")
        return isNativeCrash(exit.reason, exit.status)
    }

    internal fun isNativeCrash(reason: Int, status: Int): Boolean =
        reason == ApplicationExitInfo.REASON_CRASH_NATIVE ||
            (reason == ApplicationExitInfo.REASON_SIGNALED && status != SIGKILL)

    private fun renderer(): String? {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (display == EGL14.EGL_NO_DISPLAY) return null
        val version = IntArray(2)
        if (!EGL14.eglInitialize(display, version, 0, version, 1)) return null
        var context: EGLContext = EGL14.EGL_NO_CONTEXT
        var surface: EGLSurface = EGL14.EGL_NO_SURFACE
        return try {
            val configs = arrayOfNulls<EGLConfig>(1)
            val count = IntArray(1)
            val configAttributes = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_NONE
            )
            if (!EGL14.eglChooseConfig(display, configAttributes, 0, configs, 0, 1, count, 0) || count[0] == 0) {
                return null
            }
            val config = configs[0] ?: return null
            context = EGL14.eglCreateContext(
                display, config, EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0
            )
            if (context == EGL14.EGL_NO_CONTEXT) return null
            surface = EGL14.eglCreatePbufferSurface(
                display, config, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0
            )
            if (surface == EGL14.EGL_NO_SURFACE) return null
            if (!EGL14.eglMakeCurrent(display, surface, surface, context)) return null
            GLES20.glGetString(GLES20.GL_RENDERER)
        } catch (e: Exception) {
            Log.w(TAG, "GPU query failed", e)
            null
        } finally {
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
            if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
            EGL14.eglReleaseThread()
        }
    }
}

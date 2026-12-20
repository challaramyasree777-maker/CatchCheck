package com.example.catchcheck.opencv

import android.util.Log
import org.opencv.android.OpenCVLoader

/**
 * Shared holder for the OpenCV native library load state.
 *
 * The bundled OpenCV Java bindings call into `libopencv_java4.so` the instant a
 * native object is created (e.g. `Objdetect.getPredefinedDictionary`, `Mat`,
 * `ArucoDetector`). If no `OpenCVLoader.initLocal()` has run yet, those calls
 * throw `UnsatisfiedLinkError` ("No implementation found for long
 * org.opencv.objdetect.Objdetect.getPredefinedDictionary_0 ...").
 *
 * [CatchCheckApplication] calls [ensureLoaded] once at process start so every
 * later entry point can check [isLoaded] (or re-invoke the cached [ensureLoaded])
 * instead of re-triggering a load or crashing.
 *
 * Thread-safe: the native library is loaded at most once; later callers read the
 * cached result. Success/failure is logged with the "CatchCheck" tag.
 */
object OpenCvRuntime {

    private const val TAG = "CatchCheck"

    /** null = not attempted yet; otherwise the cached load result. */
    @Volatile
    private var loaded: Boolean? = null

    private val lock = Any()

    /** True once the OpenCV native library has been successfully loaded. */
    val isLoaded: Boolean
        get() = loaded == true

    /**
     * Load the OpenCV native library exactly once and cache the result.
     * Safe to call repeatedly and from any thread.
     *
     * @return true iff the library is now loaded.
     */
    fun ensureLoaded(): Boolean {
        loaded?.let { return it }
        synchronized(lock) {
            loaded?.let { return it }
            val ok = try {
                OpenCVLoader.initLocal()
            } catch (t: Throwable) {
                Log.e(TAG, "OpenCV native library load threw ${t.javaClass.simpleName}: ${t.message}")
                false
            }
            loaded = ok
            if (ok) {
                Log.i(TAG, "OpenCV native library (opencv_java4) loaded successfully.")
            } else {
                Log.e(TAG, "OpenCV native library (opencv_java4) failed to load.")
            }
            return ok
        }
    }
}
package com.example.catchcheck

import android.app.Application
import com.example.catchcheck.opencv.OpenCvRuntime

/**
 * Application entry point. Initialises the OpenCV native library once, before
 * any Activity or screen can touch it, so that OpenCV-backed entry points
 * (calibration, capture, AI measurement, contour analysis) never crash with
 * `UnsatisfiedLinkError`.
 */
class CatchCheckApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        OpenCvRuntime.ensureLoaded()
    }
}
package com.example

import android.app.Application
import android.util.Log
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.memory.MemoryCache
import com.google.firebase.FirebaseApp

class KathaVerseApp : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                val app = FirebaseApp.initializeApp(this)
                if (app != null) {
                    Log.d(TAG, "FirebaseApp initialized in Application.onCreate()")
                } else {
                    Log.w(TAG, "FirebaseApp.initializeApp returned null; check app/google-services.json in APK.")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "FirebaseApp initialization failed in Application.onCreate()", e)
        }
    }

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .allowRgb565(true)
            .crossfade(false)
            .build()

    private companion object {
        const val TAG = "KathaVerseApp"
    }
}

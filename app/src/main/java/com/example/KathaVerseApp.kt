package com.example

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp

class KathaVerseApp : Application() {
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

    private companion object {
        const val TAG = "KathaVerseApp"
    }
}

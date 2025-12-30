package com.nell.chat

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class NellChatApp : Application() {
    
    override fun onCreate() {
        super.onCreate()
        
        // GLOBAL CRASH CATCHER - Shows errors instead of silent crashes
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            android.util.Log.e("💥 CRASH", "Fatal error on thread: ${thread.name}", throwable)
            
            // Show crash message to user (if main thread is alive)
            try {
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    android.widget.Toast.makeText(
                        applicationContext, 
                        "💥 CRASH: ${throwable.message}\n${throwable.javaClass.simpleName}", 
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: Exception) {
                // If even toast fails, at least we logged it
                android.util.Log.e("💥 CRASH", "Failed to show toast", e)
            }
            
            // Give time for toast to show, then crash
            Thread.sleep(3000)
            android.os.Process.killProcess(android.os.Process.myPid())
        }
    }
}

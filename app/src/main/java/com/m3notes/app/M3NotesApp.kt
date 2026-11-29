package com.m3notes.app

import android.app.Application
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings

/** Configure once, before either the main screen or the standalone reader uses Firestore. */
class M3NotesApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // A killed recording may leave a temporary plaintext file in the private cache.
        java.io.File(cacheDir, "voice").deleteRecursively()
        java.io.File(cacheDir, "vault-open").deleteRecursively()
        // Best-effort cleanup if a video player was closed or the app was killed.
        val videoPrefs = getSharedPreferences("video-player-cleanup", MODE_PRIVATE)
        if (videoPrefs.getBoolean("pending", false)) {
            runCatching {
                android.webkit.WebStorage.getInstance().deleteAllData()
                android.webkit.CookieManager.getInstance().removeAllCookies(null)
                videoPrefs.edit().putBoolean("pending", false).apply()
            }
        }
        FirebaseFirestore.getInstance().firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setPersistenceEnabled(true)
            .setCacheSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
            .build()
    }
}

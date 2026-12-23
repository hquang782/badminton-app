package com.devminton.club

import android.app.Application
import com.devminton.club.data.cloud.AccountRepository
import com.devminton.club.data.cloud.CloudClubRepository
import com.devminton.club.data.cloud.UnsentMatches
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.firestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

class DevmintonApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val auth by lazy {
        Firebase.auth.apply { if (BuildConfig.FIREBASE_EMULATOR) useEmulator(EMULATOR_HOST, 9099) }
    }
    private val db by lazy {
        Firebase.firestore.apply {
            // The whole club must stay available at a court without signal.
            firestoreSettings = firestoreSettings {
                setLocalCacheSettings(persistentCacheSettings { setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED) })
            }
            if (BuildConfig.FIREBASE_EMULATOR) useEmulator(EMULATOR_HOST, 8080)
        }
    }

    val account by lazy { AccountRepository(auth, db, scope) }
    val club by lazy {
        CloudClubRepository(db, UnsentMatches(File(filesDir, "unsent-matches.json")), scope, currentUid = { account.uid.value })
    }

    private companion object {
        /** The computer's emulator, reached through `adb reverse`. */
        const val EMULATOR_HOST = "127.0.0.1"
    }
}

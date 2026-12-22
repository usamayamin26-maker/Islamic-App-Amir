package com.jhw.noorquran.ads

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/** Initializes the Google Mobile Ads SDK exactly once, after consent has been resolved. */
object AdsInitializer {

    private const val TAG = "AdsInitializer"

    private val initialized = AtomicBoolean(false)

    /** True once the SDK finished initializing (i.e. consent was resolved first). */
    @Volatile
    var isInitialized = false
        private set

    fun initializeIfNeeded(context: Context, onInitialized: () -> Unit) {
        if (initialized.getAndSet(true)) {
            onInitialized()
            return
        }
        val appContext = context.applicationContext
        // The Next-Gen SDK must be started off the main thread.
        thread(name = "ads-init") {
            val config = InitializationConfig.Builder(applicationId(appContext))
                .setNativeValidatorDisabled()
                .build()
            MobileAds.initialize(appContext, config) { status ->
                // Debug only: each mediation adapter and whether it started.
                if (AdsController.isDebug) status.adapterStatusMap.forEach { (adapter, state) ->
                    Log.d(TAG, "Adapter $adapter: ${state.initializationState} ${state.description}")
                }
                onMain {
                    isInitialized = true
                    onInitialized()
                }
            }
        }
    }

    /** The AdMob app id of the manifest: the consent form reads it there too, so it has one home. */
    private fun applicationId(context: Context): String =
        context.packageManager.getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
            .metaData?.getString(APPLICATION_ID_KEY).orEmpty()

    private const val APPLICATION_ID_KEY = "com.google.android.gms.ads.APPLICATION_ID"
}

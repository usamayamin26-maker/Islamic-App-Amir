package com.jhw.noorquran.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import androidx.core.content.getSystemService
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged

/** The phone's network, now and at every change, for as long as somebody collects it. */
class NetworkMonitor(private val context: Context) {

    val isOnline: Flow<Boolean> = observe { it.isValidated() }

    /** Online without paying for it: Wi-Fi, as a rule. */
    val isUnmetered: Flow<Boolean> = observe {
        it.isValidated() && it.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private fun NetworkCapabilities.isValidated() = hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

    private fun observe(read: (NetworkCapabilities) -> Boolean): Flow<Boolean> = callbackFlow {
        val manager = context.getSystemService<ConnectivityManager>()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                trySend(read(capabilities))
            }

            override fun onLost(network: Network) {
                trySend(false)
            }
        }
        val registered = try {
            trySend(manager?.getNetworkCapabilities(manager.activeNetwork)?.let(read) == true)
            manager?.registerDefaultNetworkCallback(callback)
            manager != null
        } catch (e: Exception) {
            Log.w(TAG, "Watching the network failed", e)
            false
        }
        awaitClose { if (registered) manager?.unregisterNetworkCallback(callback) }
    }.conflate().distinctUntilChanged()

    private companion object {
        const val TAG = "NetworkMonitor"
    }
}

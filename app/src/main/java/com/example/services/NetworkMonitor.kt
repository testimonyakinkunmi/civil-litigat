package com.example.services

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight offline-first connectivity monitor backed by Android ConnectivityManager.
 * Exposes a reactive StateFlow<Boolean> so online-only integrations (email sync, Clarity,
 * AdMob, Play In-App Review) activate cleanly when internet returns and fail silently offline.
 */
class NetworkMonitor(context: Context) {
    private val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val _isOnline = MutableStateFlow(checkCurrentlyOnline())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private var callback: ConnectivityManager.NetworkCallback? = null

    fun start() {
        val manager = cm ?: return
        if (callback != null) return
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                _isOnline.value = checkCurrentlyOnline()
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                _isOnline.value = hasValidatedInternet(capabilities)
            }

            override fun onLost(network: Network) {
                _isOnline.value = checkCurrentlyOnline()
            }
        }
        try {
            manager.registerDefaultNetworkCallback(cb)
            callback = cb
            _isOnline.value = checkCurrentlyOnline()
        } catch (_: Exception) {
            _isOnline.value = checkCurrentlyOnline()
        }
    }

    fun stop() {
        val manager = cm ?: return
        val cb = callback ?: return
        try {
            manager.unregisterNetworkCallback(cb)
        } catch (_: Exception) {
            // Safe ignore
        } finally {
            callback = null
        }
    }

    fun refreshNow(): Boolean {
        val online = checkCurrentlyOnline()
        _isOnline.value = online
        return online
    }

    private fun checkCurrentlyOnline(): Boolean {
        val manager = cm ?: return false
        return try {
            val active = manager.activeNetwork ?: return false
            val caps = manager.getNetworkCapabilities(active) ?: return false
            hasValidatedInternet(caps)
        } catch (_: Exception) {
            false
        }
    }

    private fun hasValidatedInternet(caps: NetworkCapabilities): Boolean {
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}

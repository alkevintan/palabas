package com.aktivesolutions.palabas.phone

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import java.net.Inet4Address
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The TV's own address on Wi-Fi or Ethernet, or null when it is on neither. A VPN's address is no use to a phone. */
class HomeNetwork(context: Context) {
    private val manager = context.getSystemService(ConnectivityManager::class.java)
    private val addresses = LinkedHashMap<Network, String>()
    private val current = MutableStateFlow<String?>(null)
    val address: StateFlow<String?> = current

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onLinkPropertiesChanged(network: Network, properties: LinkProperties) {
            val ip = properties.linkAddresses.map { it.address }.filterIsInstance<Inet4Address>()
                .firstOrNull { !it.isLoopbackAddress && !it.isLinkLocalAddress }?.hostAddress
            change { if (ip == null) addresses.remove(network) else addresses[network] = ip }
        }

        override fun onLost(network: Network) = change { addresses.remove(network) }
    }

    private fun change(edit: () -> Unit) = synchronized(addresses) {
        edit()
        current.value = addresses.values.firstOrNull()
    }

    fun start() {
        // A new request already leaves VPNs out.
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
            .build()
        manager.registerNetworkCallback(request, callback)
    }

    fun stop() {
        manager.unregisterNetworkCallback(callback)
        change { addresses.clear() }
    }
}

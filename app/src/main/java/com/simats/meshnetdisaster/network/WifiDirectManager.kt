package com.simats.meshnetdisaster.network

import android.annotation.SuppressLint
import android.content.Context
import android.net.MacAddress
import android.net.NetworkInfo
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pDeviceList
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Looper

class WifiDirectManager(
    context: Context,
    private val onPeersChanged: (List<WifiP2pDevice>) -> Unit,
    private val onP2pStateChanged: (enabled: Boolean) -> Unit,
    private val onConnectionInfo: (info: WifiP2pInfo) -> Unit,
    private val onDisconnected: () -> Unit
) {
    private val manager: WifiP2pManager =
        context.getSystemService(Context.WIFI_P2P_SERVICE) as WifiP2pManager

    private val channel: WifiP2pManager.Channel =
        manager.initialize(context, Looper.getMainLooper()) { }

    private fun buildConfig(deviceAddress: String): WifiP2pConfig {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Android 13+ prefers Builder + MacAddress
            WifiP2pConfig.Builder()
                .setDeviceAddress(MacAddress.fromString(deviceAddress))
                .build()
        } else {
            @Suppress("DEPRECATION")
            WifiP2pConfig().apply {
                @Suppress("DEPRECATION")
                this.deviceAddress = deviceAddress
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startDiscovery(onResult: (success: Boolean, msg: String) -> Unit) {
        try {
            manager.discoverPeers(channel, object : WifiP2pManager.ActionListener {
                override fun onSuccess() = onResult(true, "Discovery started ✅")
                override fun onFailure(reason: Int) = onResult(false, "Discovery failed ❌ reason=$reason")
            })
        } catch (se: SecurityException) {
            onResult(false, "Missing permission ❌")
        }
    }

    @SuppressLint("MissingPermission")
    fun requestPeers() {
        try {
            manager.requestPeers(channel) { peers: WifiP2pDeviceList? ->
                val list = peers?.deviceList?.toList() ?: emptyList()
                onPeersChanged(list)
            }
        } catch (_: SecurityException) {
            onPeersChanged(emptyList())
        }
    }

    @SuppressLint("MissingPermission")
    fun connect(deviceAddress: String, onResult: (success: Boolean, msg: String) -> Unit) {
        try {
            val config = buildConfig(deviceAddress)

            manager.connect(channel, config, object : WifiP2pManager.ActionListener {
                override fun onSuccess() = onResult(true, "Connecting… ✅")
                override fun onFailure(reason: Int) = onResult(false, "Connect failed ❌ reason=$reason")
            })
        } catch (se: SecurityException) {
            onResult(false, "Missing permission ❌")
        } catch (e: IllegalArgumentException) {
            onResult(false, "Bad address ❌")
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect(onResult: (success: Boolean, msg: String) -> Unit) {
        try {
            manager.removeGroup(channel, object : WifiP2pManager.ActionListener {
                override fun onSuccess() = onResult(true, "Disconnected ✅")
                override fun onFailure(reason: Int) = onResult(false, "Disconnect failed ❌ reason=$reason")
            })
        } catch (se: SecurityException) {
            onResult(false, "Missing permission ❌")
        }
    }

    @SuppressLint("MissingPermission")
    fun requestConnectionInfo() {
        try {
            manager.requestConnectionInfo(channel) { info ->
                if (info != null && info.groupFormed) onConnectionInfo(info) else onDisconnected()
            }
        } catch (_: SecurityException) {
            onDisconnected()
        }
    }

    fun handleP2pStateChanged(enabled: Boolean) {
        onP2pStateChanged(enabled)
    }

    fun handlePeersChanged() {
        requestPeers()
    }

    fun handleConnectionChanged(networkInfo: NetworkInfo?) {
        if (networkInfo?.isConnected == true) requestConnectionInfo() else onDisconnected()
    }
}
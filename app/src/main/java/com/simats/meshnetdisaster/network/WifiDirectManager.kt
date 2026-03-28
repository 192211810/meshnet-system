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
import android.os.Handler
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

    private val mainHandler = Handler(Looper.getMainLooper())
    private var disconnectRetryInProgress = false

    private fun buildConfig(deviceAddress: String): WifiP2pConfig {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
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
        } catch (_: SecurityException) {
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
        } catch (_: SecurityException) {
            onResult(false, "Missing permission ❌")
        } catch (_: IllegalArgumentException) {
            onResult(false, "Bad address ❌")
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect(onResult: (success: Boolean, msg: String) -> Unit) {
        try {
            manager.requestGroupInfo(channel) { group ->
                if (group != null) {
                    removeGroupWithRetry(onResult)
                } else {
                    cancelPendingConnection(onResult)
                }
            }
        } catch (_: SecurityException) {
            onResult(false, "Missing permission ❌")
        }
    }

    @SuppressLint("MissingPermission")
    private fun removeGroupWithRetry(onResult: (success: Boolean, msg: String) -> Unit) {
        manager.removeGroup(channel, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                disconnectRetryInProgress = false
                onResult(true, "Disconnected ✅")
            }

            override fun onFailure(reason: Int) {
                if (reason == WifiP2pManager.BUSY && !disconnectRetryInProgress) {
                    disconnectRetryInProgress = true
                    mainHandler.postDelayed({
                        manager.removeGroup(channel, object : WifiP2pManager.ActionListener {
                            override fun onSuccess() {
                                disconnectRetryInProgress = false
                                onResult(true, "Disconnected ✅")
                            }

                            override fun onFailure(reason2: Int) {
                                disconnectRetryInProgress = false
                                onResult(false, "Disconnect failed ❌ reason=$reason2")
                            }
                        })
                    }, 800)
                } else {
                    disconnectRetryInProgress = false
                    onResult(false, "Disconnect failed ❌ reason=$reason")
                }
            }
        })
    }

    @SuppressLint("MissingPermission")
    private fun cancelPendingConnection(onResult: (success: Boolean, msg: String) -> Unit) {
        manager.cancelConnect(channel, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                disconnectRetryInProgress = false
                onResult(true, "Pending connection cancelled ✅")
            }

            override fun onFailure(reason: Int) {
                disconnectRetryInProgress = false
                onResult(false, "Disconnect failed ❌ reason=$reason")
            }
        })
    }

    @SuppressLint("MissingPermission")
    fun requestConnectionInfo() {
        try {
            manager.requestConnectionInfo(channel) { info ->
                if (info != null && info.groupFormed) {
                    onConnectionInfo(info)
                } else {
                    onDisconnected()
                }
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

    @Suppress("DEPRECATION")
    fun handleConnectionChanged(networkInfo: NetworkInfo?) {
        if (networkInfo?.isConnected == true) {
            requestConnectionInfo()
        } else {
            onDisconnected()
        }
    }
}
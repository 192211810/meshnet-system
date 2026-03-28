package com.simats.meshnetdisaster.ui.devices

import android.content.Context
import android.content.IntentFilter
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pManager
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.simats.meshnetdisaster.R
import com.simats.meshnetdisaster.data.db.DatabaseProvider
import com.simats.meshnetdisaster.data.entity.PeerEntity
import com.simats.meshnetdisaster.data.repo.LogRepository
import com.simats.meshnetdisaster.data.repo.MessageRepository
import com.simats.meshnetdisaster.data.repo.PeerRepository
import com.simats.meshnetdisaster.network.ActiveLink
import com.simats.meshnetdisaster.network.AppScope
import com.simats.meshnetdisaster.network.MeshRuntimeManager
import com.simats.meshnetdisaster.network.WifiDirectBroadcastReceiver
import com.simats.meshnetdisaster.network.WifiDirectManager
import com.simats.meshnetdisaster.network.permissions.WifiDirectPermissions
import com.simats.meshnetdisaster.ui.topology.TopologyAdapter
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class DevicesFragment : Fragment(R.layout.fragment_devices) {

    private lateinit var peerRepo: PeerRepository
    private lateinit var msgRepo: MessageRepository
    private lateinit var logRepo: LogRepository

    private val adapter = TopologyAdapter(
        onPeerClick = { peer -> onPeerTapped(peer) },
        onPeerLongClick = { peer -> onPeerLongPressed(peer) }
    )

    private lateinit var wifiDirectManager: WifiDirectManager
    private var receiver: WifiDirectBroadcastReceiver? = null
    private var manualDisconnectRequested = false
    private var currentPeers: List<PeerEntity> = emptyList()

    private val intentFilter = IntentFilter().apply {
        addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
        addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
        addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
    }

    private var pendingScannerAction: (() -> Unit)? = null

    private val wifiPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result.values.all { it }
        if (granted) {
            if (pendingScannerAction != null) {
                android.util.Log.d("DevicesFragment", "Wi-Fi Direct permissions granted, starting discovery")
            }
            Toast.makeText(requireContext(), "Permission granted ✅", Toast.LENGTH_SHORT).show()
            pendingScannerAction?.invoke()
        } else {
            android.util.Log.e("DevicesFragment", "Wi-Fi Direct permissions denied")
            Toast.makeText(requireContext(), "Permission denied ❌", Toast.LENGTH_SHORT).show()
        }
        pendingScannerAction = null
    }

    private fun checkPermissionsAndDiscover(action: () -> Unit) {
        val perms = mutableListOf(
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            perms.add(android.Manifest.permission.NEARBY_WIFI_DEVICES)
        }
        
        val requiredPerms = perms.toTypedArray()
        val allGranted = requiredPerms.all {
            androidx.core.content.ContextCompat.checkSelfPermission(requireContext(), it) == android.content.pm.PackageManager.PERMISSION_GRANTED
        }

        if (allGranted) {
            android.util.Log.d("DevicesFragment", "Wi-Fi Direct permissions already granted")
            action()
        } else {
            android.util.Log.d("DevicesFragment", "Requesting Wi-Fi Direct permissions")
            pendingScannerAction = action
            wifiPermLauncher.launch(requiredPerms)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        ActiveLink.init(requireContext())
        MeshRuntimeManager.init(requireContext())

        val db = DatabaseProvider.get(requireContext())
        peerRepo = PeerRepository(db.peerDao())
        msgRepo = MessageRepository(db.messageDao())
        logRepo = LogRepository(db.logDao())

        val btnBack = view.findViewById<ImageButton>(R.id.btnBack)
        val btnScan = view.findViewById<MaterialButton>(R.id.btnScan)
        val btnDisconnect = view.findViewById<MaterialButton>(R.id.btnDisconnect)
        val btnSendSos = view.findViewById<MaterialButton>(R.id.btnSendSos)
        val rv = view.findViewById<RecyclerView>(R.id.rvDevices)

        rv.layoutManager = LinearLayoutManager(requireContext())
        rv.adapter = adapter

        btnBack.setOnClickListener { findNavController().navigateUp() }

        btnSendSos.setOnClickListener {
            if (!ActiveLink.isConnected()) {
                Toast.makeText(requireContext(), "Connect to a peer before sending SOS", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            MeshRuntimeManager.sendSosFromAnywhere()
            Toast.makeText(requireContext(), "SOS sent through active mesh link", Toast.LENGTH_SHORT).show()

            AppScope.scope.launch {
                logRepo.add("WARN", "SOS", "Manual SOS triggered from Devices screen")
            }
        }

        lifecycleScope.launch {
            peerRepo.observePeers().collectLatest { peers ->
                currentPeers = peers
                adapter.submitList(peers)
            }
        }

        wifiDirectManager = WifiDirectManager(
            context = requireContext().applicationContext,
            onPeersChanged = { devices -> savePeersToRoom(devices) },
            onP2pStateChanged = { enabled ->
                if (!enabled) {
                    Toast.makeText(requireContext(), "Wi-Fi Direct OFF", Toast.LENGTH_SHORT).show()
                }
                AppScope.scope.launch {
                    logRepo.add(
                        if (enabled) "INFO" else "WARN",
                        "WIFIDIRECT",
                        if (enabled) "Wi-Fi Direct ON" else "Wi-Fi Direct OFF"
                    )
                }
            },
            onConnectionInfo = { info ->
                MeshRuntimeManager.handleConnectionInfo(info)
                Toast.makeText(requireContext(), "Wi-Fi Direct group formed ✅", Toast.LENGTH_SHORT).show()
                android.util.Log.i("DevicesFragment", "Uploading peers after connection state change")
                wifiDirectManager.requestPeers()
            },
            onDisconnected = {
                MeshRuntimeManager.handleDisconnected()
                lifecycleScope.launch {
                    peerRepo.clearConnectedFlags()
                }

                if (manualDisconnectRequested) {
                    Toast.makeText(requireContext(), "Disconnected", Toast.LENGTH_SHORT).show()
                    manualDisconnectRequested = false
                }

                AppScope.scope.launch {
                    logRepo.add("INFO", "WIFIDIRECT", "Connection state changed to disconnected")
                }
                
                android.util.Log.i("DevicesFragment", "Uploading peers after connection state change")
                wifiDirectManager.requestPeers()
            }
        )

        receiver = WifiDirectBroadcastReceiver(wifiDirectManager)

        btnScan.setOnClickListener {
            checkPermissionsAndDiscover {
                wifiDirectManager.startDiscovery { _, msg ->
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    AppScope.scope.launch {
                        logRepo.add("INFO", "DISCOVERY", msg)
                    }
                }
            }
        }

        btnDisconnect.setOnClickListener {
            val ok = WifiDirectPermissions.ensure(requireContext(), wifiPermLauncher)
            if (!ok) return@setOnClickListener

            manualDisconnectRequested = true

            AppScope.scope.launch {
                logRepo.add("WARN", "WIFIDIRECT", "Manual disconnect requested")
            }

            wifiDirectManager.disconnect { success, msg ->
                AppScope.scope.launch {
                    logRepo.add(
                        if (success) "INFO" else "WARN",
                        "WIFIDIRECT",
                        msg
                    )
                }

                if (!success) {
                    manualDisconnectRequested = false
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        receiver?.let {
            try {
                requireContext().registerReceiver(it, intentFilter)
                AppScope.scope.launch {
                    logRepo.add("DEBUG", "RECEIVER", "Wi-Fi Direct receiver registered")
                }
            } catch (_: Exception) {
            }
        }
    }

    override fun onStop() {
        super.onStop()
        receiver?.let {
            try {
                requireContext().unregisterReceiver(it)
                AppScope.scope.launch {
                    logRepo.add("DEBUG", "RECEIVER", "Wi-Fi Direct receiver unregistered")
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun onPeerTapped(peer: PeerEntity) {
        val ok = WifiDirectPermissions.ensure(requireContext(), wifiPermLauncher)
        if (!ok) return

        if (peer.isConnected) {
            Toast.makeText(requireContext(), "Already connected", Toast.LENGTH_SHORT).show()
            return
        }

        MeshRuntimeManager.setPendingConnectDeviceId(peer.deviceId)

        AppScope.scope.launch {
            logRepo.add(
                "INFO",
                "CONNECT",
                "Connect requested device=${peer.deviceId.takeLast(6)} name=${peer.displayName}"
            )
        }

        wifiDirectManager.connect(peer.deviceId) { _, msg ->
            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            AppScope.scope.launch {
                logRepo.add("INFO", "CONNECT", msg)
            }
        }
    }

    private fun onPeerLongPressed(peer: PeerEntity) {
        if (!peer.isConnected) {
            Toast.makeText(requireContext(), "Connect to the peer first", Toast.LENGTH_SHORT).show()
            return
        }

        if (peer.nodeId.isNullOrBlank()) {
            Toast.makeText(requireContext(), "Peer node ID not available yet", Toast.LENGTH_SHORT).show()
            return
        }

        val bundle = Bundle().apply {
            putString("targetNodeId", peer.nodeId)
            putString("targetName", peer.displayName)
        }

        findNavController().navigate(R.id.action_devicesFragment_to_chatFragment, bundle)
    }

    private fun savePeersToRoom(devices: List<WifiP2pDevice>) {
        lifecycleScope.launch {
            val now = System.currentTimeMillis()

            val peers = devices.map { device ->
                val existing = currentPeers.find { it.deviceId == device.deviceAddress }
                
                val niceName = device.deviceName?.takeIf { it.isNotBlank() }
                    ?: existing?.displayName
                    ?: "Peer-${device.deviceAddress.takeLast(4)}"

                val isConnected = device.status == WifiP2pDevice.CONNECTED
                val role = if (device.isGroupOwner) "Group Owner"
                           else if (isConnected) "Client"
                           else existing?.role ?: "Unknown"

                PeerEntity(
                    deviceId = device.deviceAddress,
                    nodeId = existing?.nodeId,
                    displayName = niceName,
                    role = role,
                    isConnected = isConnected,
                    lastSeenAt = now
                )
            }

            peerRepo.upsertAll(peers)

            AppScope.scope.launch {
                logRepo.add("DEBUG", "DISCOVERY", "Peers updated count=${peers.size}")
                
                val bridgePeers = peers.map {
                    val existing = currentPeers.find { pe -> pe.deviceId == it.deviceId }
                    val wasConnected = existing?.isConnected == true
                    
                    if (!wasConnected && it.isConnected) {
                        android.util.Log.i("DevicesFragment", "Connected peer synced to backend")
                    } else if (wasConnected && !it.isConnected) {
                        android.util.Log.i("DevicesFragment", "Disconnected peer synced to backend")
                    }

                    com.simats.meshnetdisaster.network.BridgePeer(
                        deviceId = it.deviceId,
                        nodeId = it.nodeId,
                        displayName = it.displayName,
                        role = it.role,
                        isConnected = it.isConnected,
                        lastSeenAt = it.lastSeenAt
                    )
                }
                
                val success = com.simats.meshnetdisaster.network.BackendBridgeClient.uploadPeers(bridgePeers)
                if (success) {
                    android.util.Log.d("DevicesFragment", "Uploaded peers to backend bridge")
                } else {
                    android.util.Log.e("DevicesFragment", "Failed to upload peers to backend bridge")
                }
            }
        }
    }
}


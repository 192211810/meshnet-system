package com.simats.meshnetdisaster.ui.devices

import android.content.IntentFilter
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pInfo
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
import com.simats.meshnetdisaster.network.AckPacket
import com.simats.meshnetdisaster.network.ActiveLink
import com.simats.meshnetdisaster.network.AppScope
import com.simats.meshnetdisaster.network.ChatPacket
import com.simats.meshnetdisaster.network.HelloMessage
import com.simats.meshnetdisaster.network.NodeIdProvider
import com.simats.meshnetdisaster.network.WifiConnectionManager
import com.simats.meshnetdisaster.network.WifiDirectBroadcastReceiver
import com.simats.meshnetdisaster.network.WifiDirectManager
import com.simats.meshnetdisaster.network.permissions.WifiDirectPermissions
import com.simats.meshnetdisaster.routing.MeshRouter
import com.simats.meshnetdisaster.routing.RelayEnvelope
import com.simats.meshnetdisaster.routing.SeenMessageStore
import com.simats.meshnetdisaster.ui.topology.TopologyAdapter
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class DevicesFragment : Fragment(R.layout.fragment_devices) {

    private lateinit var peerRepo: PeerRepository
    private lateinit var msgRepo: MessageRepository
    private lateinit var logRepo: LogRepository

    private val adapter = TopologyAdapter { peer -> onPeerTapped(peer) }

    private lateinit var wifiDirectManager: WifiDirectManager
    private var receiver: WifiDirectBroadcastReceiver? = null

    private lateinit var connectionManager: WifiConnectionManager
    private lateinit var meshRouter: MeshRouter
    private val seenStore = SeenMessageStore()

    private lateinit var myNodeId: String
    private lateinit var myName: String

    private val intentFilter = IntentFilter().apply {
        addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
        addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
        addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
    }

    private var pendingConnectDeviceId: String? = null

    private val wifiPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result.values.all { it }
        Toast.makeText(
            requireContext(),
            if (granted) "Permission granted ✅" else "Permission denied ❌",
            Toast.LENGTH_SHORT
        ).show()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        ActiveLink.init(requireContext())

        val db = DatabaseProvider.get(requireContext())
        peerRepo = PeerRepository(db.peerDao())
        msgRepo = MessageRepository(db.messageDao())
        logRepo = LogRepository(db.logDao())

        myNodeId = NodeIdProvider.getOrCreate(requireContext())
        myName = "User-${android.os.Build.MODEL.take(10)}"

        connectionManager = WifiConnectionManager(AppScope.scope)

        meshRouter = MeshRouter(
            myNodeId = myNodeId,
            msgRepo = msgRepo,
            logRepo = logRepo,
            link = connectionManager,
            seen = seenStore
        )

        connectionManager.onState = onState@{ state ->
            if (!isAdded) return@onState

            when (state) {
                is WifiConnectionManager.State.Listening -> {
                    Toast.makeText(requireContext(), "Socket server listening", Toast.LENGTH_SHORT).show()
                    AppScope.scope.launch {
                        logRepo.add("INFO", "SOCKET", "Server listening on current link")
                    }
                }

                is WifiConnectionManager.State.Connecting -> {
                    Toast.makeText(requireContext(), "Socket connecting…", Toast.LENGTH_SHORT).show()
                    AppScope.scope.launch {
                        logRepo.add("INFO", "SOCKET", "Connecting to ${state.host}:${state.port}")
                    }
                }

                is WifiConnectionManager.State.Connected -> {
                    Toast.makeText(requireContext(), "Socket connected ✅", Toast.LENGTH_SHORT).show()

                    AppScope.scope.launch {
                        logRepo.add("INFO", "SOCKET", "Connected peer=${state.peerHost}:${state.port}")
                    }

                    ActiveLink.attach(connectionManager, meshRouter)

                    connectionManager.sendLine(myHelloJson())

                    AppScope.scope.launch {
                        logRepo.add("INFO", "HELLO", "HELLO sent name=$myName node=${myNodeId.take(8)}")
                        meshRouter.onConnectedSync()
                    }
                }

                is WifiConnectionManager.State.Error -> {
                    Toast.makeText(requireContext(), state.message, Toast.LENGTH_SHORT).show()
                    AppScope.scope.launch {
                        logRepo.add("ERROR", "SOCKET", state.message)
                    }
                }

                else -> {}
            }
        }

        connectionManager.onLineReceived = { line ->
            handleIncomingLine(line)
        }

        val btnBack = view.findViewById<ImageButton>(R.id.btnBack)
        val btnScan = view.findViewById<MaterialButton>(R.id.btnScan)
        val btnDisconnect = view.findViewById<MaterialButton>(R.id.btnDisconnect)
        val rv = view.findViewById<RecyclerView>(R.id.rvDevices)

        rv.layoutManager = LinearLayoutManager(requireContext())
        rv.adapter = adapter

        btnBack.setOnClickListener { findNavController().navigateUp() }

        lifecycleScope.launch {
            peerRepo.observePeers().collectLatest { peers ->
                adapter.submitList(peers)
            }
        }

        wifiDirectManager = WifiDirectManager(
            context = requireContext().applicationContext,
            onPeersChanged = { devices -> savePeersToRoom(devices) },
            onP2pStateChanged = { enabled ->
                if (!enabled) Toast.makeText(requireContext(), "Wi-Fi Direct OFF", Toast.LENGTH_SHORT).show()
                AppScope.scope.launch {
                    logRepo.add(
                        if (enabled) "INFO" else "WARN",
                        "WIFIDIRECT",
                        if (enabled) "Wi-Fi Direct ON" else "Wi-Fi Direct OFF"
                    )
                }
            },
            onConnectionInfo = { info -> handleConnectionInfo(info) },
            onDisconnected = {
                ActiveLink.detach()
                connectionManager.stop()

                AppScope.scope.launch {
                    logRepo.add("WARN", "WIFIDIRECT", "Disconnected from current group")
                }

                Toast.makeText(requireContext(), "Disconnected", Toast.LENGTH_SHORT).show()
            }
        )

        receiver = WifiDirectBroadcastReceiver(wifiDirectManager)

        btnScan.setOnClickListener {
            val ok = WifiDirectPermissions.ensure(requireContext(), wifiPermLauncher)
            if (!ok) return@setOnClickListener

            wifiDirectManager.startDiscovery { _, msg ->
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                AppScope.scope.launch {
                    logRepo.add("INFO", "DISCOVERY", msg)
                }
            }
        }

        btnDisconnect.setOnClickListener {
            val ok = WifiDirectPermissions.ensure(requireContext(), wifiPermLauncher)
            if (!ok) return@setOnClickListener

            ActiveLink.detach()
            connectionManager.stop()

            AppScope.scope.launch {
                logRepo.add("WARN", "WIFIDIRECT", "Manual disconnect requested")
            }

            wifiDirectManager.disconnect { _, msg ->
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                AppScope.scope.launch {
                    logRepo.add("INFO", "WIFIDIRECT", msg)
                }
            }

            lifecycleScope.launch { peerRepo.clearAll() }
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
            } catch (_: Exception) {}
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
            } catch (_: Exception) {}
        }
    }

    private fun onPeerTapped(peer: PeerEntity) {
        val ok = WifiDirectPermissions.ensure(requireContext(), wifiPermLauncher)
        if (!ok) return

        if (peer.isConnected) {
            Toast.makeText(requireContext(), "Already connected", Toast.LENGTH_SHORT).show()
            return
        }

        pendingConnectDeviceId = peer.deviceId

        AppScope.scope.launch {
            logRepo.add("INFO", "CONNECT", "Connect requested device=${peer.deviceId.takeLast(6)} name=${peer.displayName}")
        }

        wifiDirectManager.connect(peer.deviceId) { _, msg ->
            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            AppScope.scope.launch {
                logRepo.add("INFO", "CONNECT", msg)
            }
        }
    }

    private fun handleConnectionInfo(info: WifiP2pInfo) {
        val port = 8988

        AppScope.scope.launch {
            logRepo.add(
                "INFO",
                "GROUP",
                "Group formed. isGO=${info.isGroupOwner} address=${info.groupOwnerAddress?.hostAddress}"
            )
        }

        if (info.isGroupOwner) {
            connectionManager.startAsGroupOwner(port)
        } else {
            val goAddr = info.groupOwnerAddress
            if (goAddr != null) {
                viewLifecycleOwner.lifecycleScope.launch {
                    delay(1000)
                    connectionManager.startAsClient(goAddr, port)
                }
            } else {
                Toast.makeText(requireContext(), "No GroupOwner address", Toast.LENGTH_SHORT).show()
                AppScope.scope.launch {
                    logRepo.add("ERROR", "GROUP", "No GroupOwner address")
                }
            }
        }

        Toast.makeText(requireContext(), "Wi-Fi Direct group formed ✅", Toast.LENGTH_SHORT).show()
    }

    private fun handleIncomingLine(line: String) {

        val ack = AckPacket.fromJsonLine(line)
        if (ack != null) {
            AppScope.scope.launch {
                msgRepo.markDelivered(ack.messageId)
                logRepo.add("INFO", "ACK", "ACK received for msg=${ack.messageId}")
            }
            return
        }

        val hello = HelloMessage.fromJsonLine(line)
        if (hello != null) {
            val deviceId = pendingConnectDeviceId
            if (deviceId != null) {
                AppScope.scope.launch {
                    peerRepo.upsert(
                        PeerEntity(
                            deviceId = deviceId,
                            displayName = hello.name,
                            role = hello.role,
                            isConnected = true,
                            lastSeenAt = System.currentTimeMillis()
                        )
                    )
                    logRepo.add(
                        "INFO",
                        "HELLO",
                        "HELLO received from name=${hello.name} node=${hello.deviceId.take(8)} mappedDevice=${deviceId.takeLast(6)}"
                    )
                }
            }
            return
        }

        val env = RelayEnvelope.fromJsonLine(line)
        if (env != null) {
            AppScope.scope.launch {
                logRepo.add(
                    "INFO",
                    "ENVELOPE",
                    "Envelope line received msg=${env.messageId} ttl=${env.ttl} hop=${env.hopCount}"
                )
                meshRouter.onEnvelopeReceived(env)
            }
            return
        }

        val oldChat = ChatPacket.fromJsonLine(line)
        if (oldChat != null) {
            AppScope.scope.launch {
                logRepo.add("WARN", "LEGACY", "Old ChatPacket received msg=${oldChat.messageId}")
            }
        }
    }

    private fun myHelloJson(): String {
        return HelloMessage(
            deviceId = myNodeId,
            name = myName,
            role = "Civilian"
        ).toJsonLine()
    }

    private fun savePeersToRoom(devices: List<WifiP2pDevice>) {
        lifecycleScope.launch {
            val now = System.currentTimeMillis()

            val peers = devices.map { device ->
                val niceName = device.deviceName?.takeIf { it.isNotBlank() }
                    ?: "Peer-${device.deviceAddress.takeLast(4)}"

                PeerEntity(
                    deviceId = device.deviceAddress,
                    displayName = niceName,
                    role = "Civilian",
                    isConnected = false,
                    lastSeenAt = now
                )
            }

            peerRepo.upsertAll(peers)

            AppScope.scope.launch {
                logRepo.add("DEBUG", "DISCOVERY", "Peers updated count=${peers.size}")
            }
        }
    }
}
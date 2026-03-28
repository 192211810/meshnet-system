package com.simats.meshnetdisaster.ui.home

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.google.android.material.button.MaterialButton
import com.simats.meshnetdisaster.R
import com.simats.meshnetdisaster.data.db.DatabaseProvider
import com.simats.meshnetdisaster.data.repo.MessageRepository
import com.simats.meshnetdisaster.data.repo.PeerRepository
import com.simats.meshnetdisaster.network.ActiveLink
import com.simats.meshnetdisaster.network.BackendBridgeClient
import com.simats.meshnetdisaster.network.BridgeStatusSummary
import com.simats.meshnetdisaster.network.MeshRuntimeManager
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class HomeFragment : Fragment(R.layout.fragment_home) {

    private lateinit var tvWifiStatus: TextView
    private lateinit var tvDeviceRole: TextView
    private lateinit var tvPeerCount: TextView
    private lateinit var tvConnectedPeer: TextView
    private lateinit var tvPendingCount: TextView
    private lateinit var tvLastActivity: TextView
    private lateinit var tvRelayedCount: TextView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        ActiveLink.init(requireContext())
        MeshRuntimeManager.init(requireContext())

        tvWifiStatus = view.findViewById(R.id.tvWifiStatus)
        tvDeviceRole = view.findViewById(R.id.tvDeviceRole)
        tvPeerCount = view.findViewById(R.id.tvPeerCount)
        tvConnectedPeer = view.findViewById(R.id.tvConnectedPeer)
        tvPendingCount = view.findViewById(R.id.tvPendingCount)
        tvLastActivity = view.findViewById(R.id.tvLastActivity)
        tvRelayedCount = view.findViewById(R.id.tvRelayedCount)

        val btnSOS = view.findViewById<MaterialButton>(R.id.btnSOS)
        val btnDiscoverDevices = view.findViewById<MaterialButton>(R.id.btnDiscoverDevices)
        val btnOpenChat = view.findViewById<MaterialButton>(R.id.btnOpenChat)
        val btnInbox = view.findViewById<MaterialButton>(R.id.btnInbox)
        val btnOutbox = view.findViewById<MaterialButton>(R.id.btnOutbox)
        val btnTopology = view.findViewById<MaterialButton>(R.id.btnTopology)
        val btnLogs = view.findViewById<MaterialButton>(R.id.btnLogs)
        val btnSettings = view.findViewById<MaterialButton>(R.id.btnSettings)

        val db = DatabaseProvider.get(requireContext())
        val peerRepo = PeerRepository(db.peerDao())
        val msgRepo = MessageRepository(db.messageDao())

        renderStatus(
            wifiDirectStatus = resolveMeshStatus(0),
            role = getSavedRole(),
            peers = 0,
            connectedPeerText = "—",
            pending = 0,
            lastActivityMillis = null,
            relayedCount = 0
        )

        val startOfDayMillis = startOfTodayMillis()

        viewLifecycleOwner.lifecycleScope.launch {
            combine(
                ActiveLink.connectionState,
                peerRepo.observeConnectedPeers(),
                msgRepo.observePendingCount(),
                msgRepo.observeLatestActivityTime(),
                msgRepo.observeRelayedTodayCount(startOfDayMillis)
            ) { isSocketConnected, connectedPeers, pendingCount, latestActivity, relayedToday ->

                val isConnected = isSocketConnected || connectedPeers.isNotEmpty()
                val activePeerCount = if (isConnected) maxOf(1, connectedPeers.size) else 0

                android.util.Log.i("HomeFragment", "Home dashboard state updated: ${if (isConnected) "connected" else "disconnected"}")
                android.util.Log.i("HomeFragment", "Home connected peers count: $activePeerCount")

                val connectedPeerText = when {
                    !isConnected -> "—"
                    connectedPeers.isEmpty() -> "Connected to peer"
                    connectedPeers.size == 1 -> {
                        val peer = connectedPeers.first()
                        buildPeerSummary(peer.displayName, peer.role)
                    }
                    else -> {
                        val peer = connectedPeers.first()
                        "${buildPeerSummary(peer.displayName, peer.role)} +${connectedPeers.size - 1} more"
                    }
                }

                val resolvedStatus = if (isConnected) "Connected" else resolveMeshStatus(0)

                val currentSavedRole = getSavedRole()
                val role = if (isConnected && connectedPeers.isNotEmpty()) {
                    if (connectedPeers.any { it.role == "Group Owner" }) "Client"
                    else if (connectedPeers.any { it.role == "Client" }) "Group Owner"
                    else currentSavedRole
                } else currentSavedRole

                DashboardUiState(
                    wifiStatus = resolvedStatus,
                    role = role,
                    peers = activePeerCount,
                    connectedPeerText = connectedPeerText,
                    pending = pendingCount,
                    lastActivityMillis = latestActivity,
                    relayedCount = relayedToday
                )
            }.collect { state ->
                renderStatus(
                    wifiDirectStatus = state.wifiStatus,
                    role = state.role,
                    peers = state.peers,
                    connectedPeerText = state.connectedPeerText,
                    pending = state.pending,
                    lastActivityMillis = state.lastActivityMillis,
                    relayedCount = state.relayedCount
                )
            }
        }

        btnSOS.setOnClickListener {
            if (!ActiveLink.isConnected()) {
                Toast.makeText(requireContext(), "Connect to a peer before sending SOS", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            MeshRuntimeManager.sendSosFromAnywhere()
            Toast.makeText(requireContext(), "SOS sent through mesh", Toast.LENGTH_SHORT).show()
        }

        btnDiscoverDevices.setOnClickListener {
            safeNavigate(R.id.action_homeFragment_to_devicesFragment)
        }

        btnOpenChat.setOnClickListener {
            safeNavigate(R.id.action_homeFragment_to_chatFragment)
        }

        btnInbox.setOnClickListener {
            safeNavigate(R.id.action_homeFragment_to_inboxFragment)
        }

        btnOutbox.setOnClickListener {
            safeNavigate(R.id.action_homeFragment_to_outboxFragment)
        }

        btnTopology.setOnClickListener {
            safeNavigate(R.id.action_homeFragment_to_topologyFragment)
        }

        btnLogs.setOnClickListener {
            safeNavigate(R.id.action_homeFragment_to_logsFragment)
        }

        btnSettings.setOnClickListener {
            safeNavigate(R.id.action_homeFragment_to_settingsFragment)
        }
    }

    private fun safeNavigate(actionId: Int) {
        try {
            findNavController().navigate(actionId)
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "Screen not connected", Toast.LENGTH_SHORT).show()
        }
    }

    private fun resolveMeshStatus(connectedPeerCount: Int): String {
        val wm = requireContext().applicationContext
            .getSystemService(Context.WIFI_SERVICE) as WifiManager

        return when {
            !wm.isWifiEnabled -> "OFF"
            connectedPeerCount > 0 -> "Connected"
            else -> "Ready / Not Connected"
        }
    }

    private fun getSavedRole(): String {
        val prefs = requireContext().getSharedPreferences("meshnet_settings", Context.MODE_PRIVATE)
        return prefs.getString("user_role", "Civilian") ?: "Civilian"
    }

    private fun buildPeerSummary(displayName: String?, role: String?): String {
        val safeName = displayName?.takeIf { it.isNotBlank() } ?: "Unknown peer"
        val safeRole = role?.takeIf { it.isNotBlank() } ?: "Unknown role"
        return "$safeName • $safeRole"
    }

    private fun startOfTodayMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun renderStatus(
        wifiDirectStatus: String,
        role: String,
        peers: Int,
        connectedPeerText: String,
        pending: Int,
        lastActivityMillis: Long?,
        relayedCount: Int
    ) {
        tvWifiStatus.text = wifiDirectStatus
        tvDeviceRole.text = role
        tvPeerCount.text = peers.toString()
        tvConnectedPeer.text = connectedPeerText
        tvPendingCount.text = pending.toString()
        tvRelayedCount.text = relayedCount.toString()

        tvLastActivity.text = if (lastActivityMillis == null) {
            "—"
        } else {
            SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(lastActivityMillis))
        }

        when (wifiDirectStatus) {
            "Connected" -> tvWifiStatus.setTextColor(0xFF3DDC84.toInt())
            "Ready / Not Connected" -> tvWifiStatus.setTextColor(0xFFFFC857.toInt())
            else -> tvWifiStatus.setTextColor(0xFFFF6B6B.toInt())
        }

        val summary = BridgeStatusSummary(
            meshStatus = wifiDirectStatus,
            connectedPeerCount = peers,
            connectedPeerSummary = connectedPeerText,
            pendingMessages = pending,
            lastActivity = tvLastActivity.text.toString(),
            relayedMessages = relayedCount
        )

        viewLifecycleOwner.lifecycleScope.launch {
            BackendBridgeClient.uploadStatus(summary)
        }
    }

    private data class DashboardUiState(
        val wifiStatus: String,
        val role: String,
        val peers: Int,
        val connectedPeerText: String,
        val pending: Int,
        val lastActivityMillis: Long?,
        val relayedCount: Int
    )
}
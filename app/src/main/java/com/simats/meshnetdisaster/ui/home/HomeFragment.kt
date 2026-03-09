package com.simats.meshnetdisaster.ui.home

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.button.MaterialButton
import com.simats.meshnetdisaster.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HomeFragment : Fragment(R.layout.fragment_home) {

    private lateinit var tvWifiStatus: TextView
    private lateinit var tvDeviceRole: TextView
    private lateinit var tvPeerCount: TextView
    private lateinit var tvPendingCount: TextView
    private lateinit var tvLastSync: TextView
    private lateinit var tvRelayedToday: TextView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        tvWifiStatus = view.findViewById(R.id.tvWifiStatus)
        tvDeviceRole = view.findViewById(R.id.tvDeviceRole)
        tvPeerCount = view.findViewById(R.id.tvPeerCount)
        tvPendingCount = view.findViewById(R.id.tvPendingCount)
        tvLastSync = view.findViewById(R.id.tvLastSync)
        tvRelayedToday = view.findViewById(R.id.tvRelayedToday)

        val btnSOS = view.findViewById<MaterialButton>(R.id.btnSOS)
        val btnDiscoverDevices = view.findViewById<MaterialButton>(R.id.btnDiscoverDevices)
        val btnOpenChat = view.findViewById<MaterialButton>(R.id.btnOpenChat)
        val btnInbox = view.findViewById<MaterialButton>(R.id.btnInbox)
        val btnOutbox = view.findViewById<MaterialButton>(R.id.btnOutbox)
        val btnTopology = view.findViewById<MaterialButton>(R.id.btnTopology)
        val btnLogs = view.findViewById<MaterialButton>(R.id.btnLogs)
        val btnSettings = view.findViewById<MaterialButton>(R.id.btnSettings)

        renderStatus(
            wifiDirectStatus = getBasicWifiState(),
            role = "—",
            peers = 0,
            pending = 0,
            lastSyncMillis = null,
            relayedToday = 0
        )

        btnSOS.setOnClickListener {
            Toast.makeText(requireContext(), "SOS queued (demo)", Toast.LENGTH_SHORT).show()
            bumpPendingForDemo()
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

    private fun getBasicWifiState(): String {
        val wm = requireContext().applicationContext
            .getSystemService(Context.WIFI_SERVICE) as WifiManager
        return if (wm.isWifiEnabled) "Discovering" else "OFF"
    }

    private fun renderStatus(
        wifiDirectStatus: String,
        role: String,
        peers: Int,
        pending: Int,
        lastSyncMillis: Long?,
        relayedToday: Int
    ) {
        tvWifiStatus.text = wifiDirectStatus
        tvDeviceRole.text = role
        tvPeerCount.text = peers.toString()
        tvPendingCount.text = pending.toString()
        tvRelayedToday.text = relayedToday.toString()

        tvLastSync.text = if (lastSyncMillis == null) {
            "—"
        } else {
            SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(lastSyncMillis))
        }

        when (wifiDirectStatus) {
            "Connected" -> tvWifiStatus.setTextColor(0xFF3DDC84.toInt())
            "Discovering" -> tvWifiStatus.setTextColor(0xFFFFC857.toInt())
            else -> tvWifiStatus.setTextColor(0xFFFF6B6B.toInt())
        }
    }

    private fun bumpPendingForDemo() {
        val current = tvPendingCount.text.toString().toIntOrNull() ?: 0
        tvPendingCount.text = (current + 1).toString()
        tvLastSync.text = "—"
    }
}
package com.simats.meshnetdisaster.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputEditText
import com.simats.meshnetdisaster.R
import com.simats.meshnetdisaster.data.db.DatabaseProvider
import com.simats.meshnetdisaster.data.repo.LogRepository
import com.simats.meshnetdisaster.data.repo.MessageRepository
import com.simats.meshnetdisaster.data.repo.PeerRepository
import kotlinx.coroutines.launch
import java.security.MessageDigest
import java.util.Locale

class SettingsFragment : Fragment(R.layout.fragment_settings) {

    private val prefsName = "meshnet_settings"

    private val keyDisplayName = "display_name"
    private val keyRole = "user_role"
    private val keyNodeId = "node_id"
    private val keyBackgroundRelay = "background_relay"

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val prefs = requireContext().getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        val db = DatabaseProvider.get(requireContext())
        val logRepo = LogRepository(db.logDao())
        val msgRepo = MessageRepository(db.messageDao())
        val peerRepo = PeerRepository(db.peerDao())

        val etDisplayName = view.findViewById<TextInputEditText>(R.id.etDisplayName)
        val tvNodeId = view.findViewById<TextView>(R.id.tvNodeId)
        val rgRole = view.findViewById<RadioGroup>(R.id.rgRole)
        val rbCivilian = view.findViewById<RadioButton>(R.id.rbCivilian)
        val rbRescuer = view.findViewById<RadioButton>(R.id.rbRescuer)
        val rbOfficer = view.findViewById<RadioButton>(R.id.rbOfficer)
        val btnSaveProfile = view.findViewById<MaterialButton>(R.id.btnEditProfile)

        val switchBackgroundRelay = view.findViewById<MaterialSwitch>(R.id.switchBackgroundRelay)

        val rowClearLogs = view.findViewById<View>(R.id.rowClearLogs)
        val rowClearDeliveredOutbox = view.findViewById<View>(R.id.rowClearDeliveredOutbox)
        val rowClearPeers = view.findViewById<View>(R.id.rowClearPeers)
        val rowResetAll = view.findViewById<View>(R.id.rowResetAll)

        val rowSubscription = view.findViewById<View>(R.id.rowSubscription)
        val rowAbout = view.findViewById<View>(R.id.rowAbout)
        val rowPermissions = view.findViewById<View>(R.id.rowPermissions)
        val rowHelp = view.findViewById<View>(R.id.rowHelp)
        val rowReport = view.findViewById<View>(R.id.rowReport)

        val nodeId = prefs.getString(keyNodeId, null) ?: generateNodeId().also {
            prefs.edit { putString(keyNodeId, it) }
        }
        tvNodeId.text = getString(R.string.settings_node_id_format, nodeId)

        etDisplayName.setText(prefs.getString(keyDisplayName, "") ?: "")

        when (prefs.getString(keyRole, "Civilian")) {
            "Rescuer" -> rbRescuer.isChecked = true
            "Officer" -> rbOfficer.isChecked = true
            else -> rbCivilian.isChecked = true
        }

        btnSaveProfile.setOnClickListener {
            val name = etDisplayName.text?.toString()?.trim().orEmpty()
            val role = when (rgRole.checkedRadioButtonId) {
                R.id.rbRescuer -> "Rescuer"
                R.id.rbOfficer -> "Officer"
                else -> "Civilian"
            }

            if (name.isBlank()) {
                toast("Enter display name")
                return@setOnClickListener
            }

            prefs.edit {
                putString(keyDisplayName, name)
                putString(keyRole, role)
            }

            toast("Profile saved")
        }

        switchBackgroundRelay.isChecked = prefs.getBoolean(keyBackgroundRelay, true)
        switchBackgroundRelay.setOnCheckedChangeListener { _, value ->
            prefs.edit { putBoolean(keyBackgroundRelay, value) }
            toast(if (value) "Background relay enabled" else "Background relay disabled")
        }

        rowClearLogs.setOnClickListener {
            lifecycleScope.launch {
                logRepo.clearAll()
                toast("Logs cleared")
            }
        }

        rowClearDeliveredOutbox.setOnClickListener {
            lifecycleScope.launch {
                msgRepo.clearDeliveredOutbox()
                toast("Delivered outbox cleared")
            }
        }

        rowClearPeers.setOnClickListener {
            lifecycleScope.launch {
                peerRepo.clearAll()
                toast("Discovered peers cleared")
            }
        }

        rowResetAll.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("Reset All Mesh Data")
                .setMessage("This will clear messages, peers, and logs. Continue?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Reset") { _, _ ->
                    lifecycleScope.launch {
                        msgRepo.clearAll()
                        peerRepo.clearAll()
                        logRepo.clearAll()
                        toast("All mesh data reset")
                    }
                }
                .show()
        }

        rowSubscription.setOnClickListener {
            val intent = Intent(requireContext(), com.simats.meshnetdisaster.SubscriptionActivity::class.java)
            startActivity(intent)
        }

        rowAbout.setOnClickListener {
            findNavController().navigate(R.id.aboutFragment)
        }

        rowPermissions.setOnClickListener {
            try {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", requireContext().packageName, null)
                }
                startActivity(intent)
            } catch (_: Exception) {
                toast("Unable to open settings")
            }
        }

        rowHelp.setOnClickListener {
            findNavController().navigate(R.id.helpFragment)
        }

        rowReport.setOnClickListener {
            val email = Intent(Intent.ACTION_SENDTO).apply {
                data = "mailto:".toUri()
                putExtra(Intent.EXTRA_SUBJECT, "MeshNet Bug Report")
            }
            try {
                startActivity(email)
            } catch (_: Exception) {
                toast("No email app found")
            }
        }
    }

    private fun toast(msg: String) {
        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
    }

    @Suppress("HardwareIds")
    private fun generateNodeId(): String {
        val androidId = Settings.Secure.getString(
            requireContext().contentResolver,
            Settings.Secure.ANDROID_ID
        ) ?: "unknown"

        val hash = sha256(androidId).uppercase(Locale.US)
        return "MN-" + hash.take(6)
    }

    private fun sha256(input: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
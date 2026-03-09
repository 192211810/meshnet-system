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
import androidx.fragment.app.Fragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputEditText
import com.simats.meshnetdisaster.R
import java.security.MessageDigest
import java.util.Locale

class SettingsFragment : Fragment(R.layout.fragment_settings) {

    private val prefsName = "meshnet_settings"

    private val keyDisplayName = "display_name"
    private val keyRole = "user_role"
    private val keyNodeId = "node_id"

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val prefs = requireContext().getSharedPreferences(prefsName, Context.MODE_PRIVATE)

        // --- Profile views ---
        val etDisplayName = view.findViewById<TextInputEditText>(R.id.etDisplayName)
        val tvNodeId = view.findViewById<TextView>(R.id.tvNodeId)
        val rgRole = view.findViewById<RadioGroup>(R.id.rgRole)
        val rbCivilian = view.findViewById<RadioButton>(R.id.rbCivilian)
        val rbRescuer = view.findViewById<RadioButton>(R.id.rbRescuer)
        val rbOfficer = view.findViewById<RadioButton>(R.id.rbOfficer)
        val btnSaveProfile = view.findViewById<MaterialButton>(R.id.btnEditProfile)

        // Ensure Node ID exists once
        val nodeId = prefs.getString(keyNodeId, null) ?: generateNodeId().also {
            prefs.edit().putString(keyNodeId, it).apply()
        }
        tvNodeId.text = "Node: $nodeId"

        // Load profile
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

            prefs.edit()
                .putString(keyDisplayName, name)
                .putString(keyRole, role)
                .apply()

            toast("Profile saved")
        }

        // --- Existing switches ---
        val switchAutoConnect = view.findViewById<MaterialSwitch>(R.id.switchAutoConnect)
        val switchBackgroundRelay = view.findViewById<MaterialSwitch>(R.id.switchBackgroundRelay)
        val switchBatterySaver = view.findViewById<MaterialSwitch>(R.id.switchBatterySaver)

        switchAutoConnect.isChecked = prefs.getBoolean("auto_connect", true)
        switchBackgroundRelay.isChecked = prefs.getBoolean("background_relay", true)
        switchBatterySaver.isChecked = prefs.getBoolean("battery_saver", false)

        switchAutoConnect.setOnCheckedChangeListener { _, value ->
            prefs.edit().putBoolean("auto_connect", value).apply()
        }
        switchBackgroundRelay.setOnCheckedChangeListener { _, value ->
            prefs.edit().putBoolean("background_relay", value).apply()
        }
        switchBatterySaver.setOnCheckedChangeListener { _, value ->
            prefs.edit().putBoolean("battery_saver", value).apply()
        }

        // About row (keep simple for now)
        view.findViewById<View>(R.id.rowAbout).setOnClickListener {
            toast("About screen coming soon")
        }

        // Permissions row
        view.findViewById<View>(R.id.rowPermissions).setOnClickListener {
            try {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", requireContext().packageName, null)
                }
                startActivity(intent)
            } catch (e: Exception) {
                toast("Unable to open settings")
            }
        }

        // Help row
        view.findViewById<View>(R.id.rowHelp).setOnClickListener {
            toast("Help / FAQ coming soon")
        }

        // Report row
        view.findViewById<View>(R.id.rowReport).setOnClickListener {
            val email = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:")
                putExtra(Intent.EXTRA_SUBJECT, "MeshNet Bug Report")
            }
            try {
                startActivity(email)
            } catch (e: Exception) {
                toast("No email app found")
            }
        }
    }

    private fun toast(msg: String) {
        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
    }

    private fun generateNodeId(): String {
        val androidId = Settings.Secure.getString(
            requireContext().contentResolver,
            Settings.Secure.ANDROID_ID
        ) ?: "unknown"

        val hash = sha256(androidId).uppercase(Locale.US)
        return "MN-" + hash.take(6) // ex: MN-A3B4C2
    }

    private fun sha256(input: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
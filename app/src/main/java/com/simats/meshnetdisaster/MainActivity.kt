package com.simats.meshnetdisaster

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.navigation.fragment.NavHostFragment
import com.simats.meshnetdisaster.network.MeshRuntimeManager
import com.simats.meshnetdisaster.service.MeshForegroundService

class MainActivity : AppCompatActivity() {

    private var serviceStartAttempted = false

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
            startMeshForegroundServiceSafely()
            handleIntentNavigation(intent)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        MeshRuntimeManager.init(this)
        requestMeshPermissionsIfNeeded()
        handleIntentNavigation(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntentNavigation(intent)
    }

    private fun requestMeshPermissionsIfNeeded() {
        val needed = mutableListOf<String>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!has(Manifest.permission.NEARBY_WIFI_DEVICES)) {
                needed += Manifest.permission.NEARBY_WIFI_DEVICES
            }
            if (!has(Manifest.permission.POST_NOTIFICATIONS)) {
                needed += Manifest.permission.POST_NOTIFICATIONS
            }
        } else {
            if (!has(Manifest.permission.ACCESS_FINE_LOCATION)) {
                needed += Manifest.permission.ACCESS_FINE_LOCATION
            }
        }

        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        } else {
            startMeshForegroundServiceSafely()
        }
    }

    private fun startMeshForegroundServiceSafely() {
        if (serviceStartAttempted) return
        serviceStartAttempted = true

        try {
            val intent = Intent(this, MeshForegroundService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(this, intent)
            } else {
                startService(intent)
            }
        } catch (_: Exception) {
        }
    }

    private fun handleIntentNavigation(intent: Intent?) {
        val destination = intent?.getStringExtra(MeshForegroundService.EXTRA_OPEN_DESTINATION)
            ?: return

        val navHostFragment =
            supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as? NavHostFragment
                ?: return

        val navController = navHostFragment.navController

        when (destination) {
            MeshForegroundService.DEST_INBOX -> {
                val currentDestId = navController.currentDestination?.id
                if (currentDestId != R.id.inboxFragment) {
                    try {
                        navController.navigate(R.id.inboxFragment)
                    } catch (_: Exception) {
                    }
                }
            }
        }

        intent.removeExtra(MeshForegroundService.EXTRA_OPEN_DESTINATION)
    }

    private fun has(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            permission
        ) == PackageManager.PERMISSION_GRANTED
    }
}
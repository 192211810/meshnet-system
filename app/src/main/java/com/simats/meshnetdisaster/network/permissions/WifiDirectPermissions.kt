package com.simats.meshnetdisaster.network.permissions

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.result.ActivityResultLauncher
import androidx.core.content.ContextCompat

object WifiDirectPermissions {

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    fun hasAllRequired(context: Context): Boolean {
        return requiredPermissions().all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    /**
     * Returns true if already granted.
     * If not granted, it triggers the permission prompt and returns false.
     */
    fun ensure(
        context: Context,
        launcher: ActivityResultLauncher<Array<String>>
    ): Boolean {
        return if (hasAllRequired(context)) {
            true
        } else {
            launcher.launch(requiredPermissions())
            false
        }
    }
}
package com.baseos.companion.service

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.baseos.companion.BaseOsApp
import com.baseos.companion.data.api.LastHandsetLocation

/**
 * Listens strictly to Classic Bluetooth HFP / ACL disconnect events (NO BLE / SPP stacks).
 * Records the phone's last known GPS coordinates so the user can find where the handset disconnected.
 */
class HfpDisconnectReceiver : BroadcastReceiver() {

    @Suppress("DEPRECATION")
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val isDisconnect = when (action) {
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> true
            BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED -> {
                intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1) == BluetoothProfile.STATE_DISCONNECTED
            }
            else -> false
        }
        if (!isDisconnect) return

        val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
        val deviceName = runCatching {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
            ) {
                device?.name
            } else {
                null
            }
        }.getOrNull() ?: com.baseos.companion.BrandConfig.HANDSET_DEFAULT_NAME

        val app = context.applicationContext as? BaseOsApp ?: return
        val loc = getBestLastLocation(context) ?: return
        app.repository.saveLastLocation(
            LastHandsetLocation(
                latitude = loc.latitude,
                longitude = loc.longitude,
                accuracyMeters = loc.accuracy.coerceAtLeast(5f),
                timestampMs = System.currentTimeMillis(),
                batteryPct = app.repository.state.value.status.batteryPct,
                isExample = false,
                deviceName = deviceName
            )
        )
    }

    companion object {
        @SuppressLint("MissingPermission")
        fun getBestLastLocation(context: Context): Location? {
            val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (!fine && !coarse) return null
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
            val providers = listOfNotNull(
                if (fine) LocationManager.GPS_PROVIDER else null,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER
            )
            return providers.mapNotNull { provider ->
                runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
            }.maxByOrNull { it.time }
        }
    }
}

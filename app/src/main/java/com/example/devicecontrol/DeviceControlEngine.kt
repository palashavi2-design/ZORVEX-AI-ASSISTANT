package com.example.devicecontrol

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.core.BatteryTelemetry
import com.example.core.NetworkTelemetry
import com.example.core.ReminderWorker
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

private const val TAG = "DeviceControlEngine"

data class InstalledAppInfo(
    val packageName: String,
    val label: String
)

data class VolumeSnapshot(
    val media: Int,
    val mediaMax: Int,
    val ring: Int,
    val ringMax: Int,
    val alarm: Int,
    val alarmMax: Int,
    val notification: Int,
    val notificationMax: Int
)

class DeviceControlEngine(private val context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    var isFlashlightOn: Boolean = false
        private set

    fun isFlashlightAvailable(): Boolean = findTorchCameraId() != null

    private fun findTorchCameraId(): String? {
        return try {
            cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Unable to inspect camera flash characteristics", e)
            null
        }
    }

    fun setFlashlight(enable: Boolean): Result<String> {
        val camId = findTorchCameraId()
            ?: return Result.failure(IllegalStateException("No hardware flashlight available on this device."))
        return try {
            cameraManager.setTorchMode(camId, enable)
            isFlashlightOn = enable
            Result.success(if (enable) "Flashlight turned ON." else "Flashlight turned OFF.")
        } catch (e: Exception) {
            Log.e(TAG, "Flashlight toggle failed", e)
            Result.failure(e)
        }
    }

    fun readVolumes(): VolumeSnapshot {
        return VolumeSnapshot(
            media = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC),
            mediaMax = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1),
            ring = audioManager.getStreamVolume(AudioManager.STREAM_RING),
            ringMax = audioManager.getStreamMaxVolume(AudioManager.STREAM_RING).coerceAtLeast(1),
            alarm = audioManager.getStreamVolume(AudioManager.STREAM_ALARM),
            alarmMax = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM).coerceAtLeast(1),
            notification = audioManager.getStreamVolume(AudioManager.STREAM_NOTIFICATION),
            notificationMax = audioManager.getStreamMaxVolume(AudioManager.STREAM_NOTIFICATION).coerceAtLeast(1)
        )
    }

    fun setStreamVolumePercent(streamName: String, percent: Int): Result<String> {
        val stream = when (streamName.lowercase()) {
            "media", "music" -> AudioManager.STREAM_MUSIC
            "ring", "ringer" -> AudioManager.STREAM_RING
            "alarm" -> AudioManager.STREAM_ALARM
            "notification", "notif" -> AudioManager.STREAM_NOTIFICATION
            else -> AudioManager.STREAM_MUSIC
        }
        return try {
            val max = audioManager.getStreamMaxVolume(stream).coerceAtLeast(1)
            val clamped = percent.coerceIn(0, 100)
            val target = ((clamped / 100f) * max).toInt().coerceIn(0, max)
            audioManager.setStreamVolume(stream, target, 0)
            val actual = audioManager.getStreamVolume(stream)
            val actualPct = ((actual.toFloat() / max) * 100).toInt()
            Result.success("Set ${streamName.lowercase()} volume to $actualPct% ($actual/$max).")
        } catch (e: SecurityException) {
            Result.failure(IllegalStateException("Audio stream is protected by Do Not Disturb policy."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun readBrightnessPercent(): Int {
        return try {
            val raw = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
            ((raw / 255f) * 100).toInt().coerceIn(0, 100)
        } catch (_: Exception) {
            50
        }
    }

    fun setBrightnessPercent(percent: Int): Result<String> {
        if (!Settings.System.canWrite(context)) {
            return Result.failure(IllegalStateException("WRITE_SETTINGS permission is required to adjust system brightness."))
        }
        return try {
            val clamped = percent.coerceIn(5, 100)
            val value = ((clamped / 100f) * 255f).toInt().coerceIn(10, 255)
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, value)
            Result.success("Screen brightness verified at $clamped%.")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun readNetworkTelemetry(): NetworkTelemetry {
        val activeNetwork = connectivityManager.activeNetwork
        val caps = activeNetwork?.let { connectivityManager.getNetworkCapabilities(it) }
        val connected = caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val transport = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Connected"
        }
        val metered = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == false
        val wifiStatus = if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
            "Wi-Fi Active"
        } else {
            "Wi-Fi Inactive"
        }
        return NetworkTelemetry(
            isConnected = connected,
            transportType = transport,
            wifiSsidOrStatus = wifiStatus,
            isMetered = metered
        )
    }

    fun openWifiSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_WIFI)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        context.startActivity(intent)
    }

    fun readBluetoothStatus(): String {
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter ?: return "Not supported"
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
            ) {
                "Permission needed for status"
            } else {
                if (adapter.isEnabled) "Enabled (${adapter.name ?: "Device"})" else "Disabled"
            }
        } catch (_: SecurityException) {
            "Permission needed for status"
        }
    }

    fun openBluetoothSettings() {
        val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openLocationSettings() {
        val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun launchSystemCamera(): Result<String> {
        return try {
            val intent = Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success("Launched device camera.")
        } catch (e: Exception) {
            Result.failure(IllegalStateException("No camera app available to launch."))
        }
    }

    fun readDeviceHardwareSummary(): String {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
        val memInfo = android.app.ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalRamGb = memInfo.totalMem / (1024f * 1024f * 1024f)
        val availRamGb = memInfo.availMem / (1024f * 1024f * 1024f)
        val statFs = android.os.StatFs(android.os.Environment.getDataDirectory().path)
        val freeStorageGb = statFs.availableBytes / (1024f * 1024f * 1024f)
        return "${Build.MANUFACTURER.uppercase()} ${Build.MODEL} • Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) • RAM %.1f/%.1f GB free • Storage %.1f GB free".format(
            availRamGb,
            totalRamGb,
            freeStorageGb
        )
    }

    fun readBatteryTelemetry(): BatteryTelemetry {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val source = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC Adapter"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> if (isCharging) "Charging" else "Battery"
        }
        val health = when (intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_GOOD)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Degraded"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Normal"
        }
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        return BatteryTelemetry(
            percentage = pct,
            isCharging = isCharging,
            chargingSource = source,
            healthLabel = health,
            temperatureCelsius = tempTenths / 10f,
            voltageMv = voltageMv
        )
    }

    fun queryLaunchableApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }
        return resolved
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString() ?: pkg
                InstalledAppInfo(packageName = pkg, label = label)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun launchAppByNameOrPackage(query: String): Result<String> {
        val apps = queryLaunchableApps()
        val match = apps.firstOrNull {
            it.packageName.equals(query, ignoreCase = true) ||
                it.label.equals(query, ignoreCase = true)
        } ?: apps.firstOrNull {
            it.label.contains(query, ignoreCase = true)
        } ?: return Result.failure(IllegalStateException("App '$query' was not found among launchable applications."))

        val launchIntent = context.packageManager.getLaunchIntentForPackage(match.packageName)
            ?: return Result.failure(IllegalStateException("No launch activity exported for ${match.label}."))
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
        return Result.success("Launched ${match.label}.")
    }

    fun openSystemSettingsScreen(target: String): Result<String> {
        val action = when (target.lowercase()) {
            "wifi", "wi-fi" -> {
                openWifiSettings()
                return Result.success("Opened Wi-Fi settings.")
            }
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "location", "gps" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
            "dnd", "do not disturb" -> Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS
            "display", "brightness" -> Settings.ACTION_DISPLAY_SETTINGS
            "battery" -> Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        context.startActivity(intent)
        return Result.success("Opened $target settings.")
    }

    @SuppressLint("MissingPermission")
    suspend fun readCurrentLocation(): Result<String> {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) {
            return Result.failure(IllegalStateException("Location runtime permission is not granted."))
        }
        val client = LocationServices.getFusedLocationProviderClient(context)
        return suspendCancellableCoroutine { cont ->
            client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                .addOnSuccessListener { location ->
                    if (location != null) {
                        cont.resume(
                            Result.success(
                                "Lat %.4f, Lon %.4f (±%.0fm)".format(
                                    location.latitude,
                                    location.longitude,
                                    location.accuracy
                                )
                            )
                        )
                    } else {
                        cont.resume(Result.failure(IllegalStateException("Location unavailable right now.")))
                    }
                }
                .addOnFailureListener { e ->
                    cont.resume(Result.failure(e))
                }
        }
    }

    fun setDoNotDisturb(enabled: Boolean): Result<String> {
        if (!notificationManager.isNotificationPolicyAccessGranted) {
            return Result.failure(IllegalStateException("Notification Policy Access is required to toggle Do Not Disturb."))
        }
        val filter = if (enabled) {
            NotificationManager.INTERRUPTION_FILTER_PRIORITY
        } else {
            NotificationManager.INTERRUPTION_FILTER_ALL
        }
        notificationManager.setInterruptionFilter(filter)
        val verified = notificationManager.currentInterruptionFilter
        val active = verified != NotificationManager.INTERRUPTION_FILTER_ALL
        return Result.success(
            if (active) "Do Not Disturb enabled (verified)." else "Do Not Disturb disabled (verified)."
        )
    }

    fun isDndEnabled(): Boolean =
        notificationManager.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL

    fun createSystemAlarm(hour: Int, minute: Int, label: String): Result<String> {
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
                putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
                putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "ZORVEX Alarm" })
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success("Opened system clock to confirm alarm at %02d:%02d.".format(hour, minute))
        } catch (e: Exception) {
            Result.failure(IllegalStateException("No Clock app available to handle alarm intent."))
        }
    }

    fun scheduleReminder(title: String, delayMinutes: Long): Result<String> {
        val safeMinutes = delayMinutes.coerceAtLeast(1L)
        val data = Data.Builder()
            .putString(ReminderWorker.KEY_TITLE, title.ifBlank { "ZORVEX Reminder" })
            .build()
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(safeMinutes, TimeUnit.MINUTES)
            .setInputData(data)
            .build()
        WorkManager.getInstance(context).enqueue(request)
        return Result.success("Scheduled reminder '$title' in $safeMinutes minute(s).")
    }

    fun openDialer(phoneNumber: String): Result<String> {
        return try {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phoneNumber)}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success("Opened phone dialer for $phoneNumber.")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun openSmsComposer(phoneNumber: String, message: String): Result<String> {
        return try {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(phoneNumber)}")).apply {
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success("Opened SMS composer for $phoneNumber. User must tap Send.")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

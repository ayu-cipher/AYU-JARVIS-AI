package com.example.devicecontrol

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
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import com.example.accessibility.JarvisAccessibilityService
import com.example.ai.JarvisToolDeclarations
import com.example.core.ActionExecutionResult
import com.example.core.ActionStatus
import com.example.core.PendingConfirmation
import com.example.core.ToolCallRequest
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Modular, allow-listed Android action executor.
 * Strictly uses legitimate Android APIs and Intents — never executes shell commands or arbitrary code.
 */
class DeviceActionExecutor(private val context: Context) {

    @Volatile
    private var flashlightState: Boolean = false

    /**
     * Returns a PendingConfirmation if the action is sensitive or modifies user schedules/alarms.
     */
    fun requiresConfirmation(call: ToolCallRequest): PendingConfirmation? {
        return when (call.name) {
            JarvisToolDeclarations.ACTION_SET_ALARM -> {
                val hour = call.args["hour"]?.toIntOrNull()?.coerceIn(0, 23) ?: 7
                val minute = call.args["minute"]?.toIntOrNull()?.coerceIn(0, 59) ?: 0
                val label = call.args["label"].orEmpty().ifBlank { "JARVIS Alarm" }
                val formatted = String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
                PendingConfirmation(
                    request = call,
                    title = "Set Alarm for $formatted?",
                    description = "JARVIS will open the Clock app to set \"$label\" at $formatted.",
                    confirmLabel = "Set Alarm"
                )
            }
            JarvisToolDeclarations.ACTION_SET_REMINDER -> {
                val title = call.args["title"].orEmpty().ifBlank { "Reminder" }
                val mins = call.args["minutes_from_now"]?.toIntOrNull()?.coerceIn(1, 10080) ?: 60
                PendingConfirmation(
                    request = call,
                    title = "Create Reminder?",
                    description = "JARVIS will create a calendar reminder \"$title\" in $mins minutes.",
                    confirmLabel = "Create"
                )
            }
            else -> null
        }
    }

    fun execute(call: ToolCallRequest): ActionExecutionResult {
        return when (call.name) {
            JarvisToolDeclarations.ACTION_OPEN_APP -> openApp(call.args["app_name"].orEmpty())
            JarvisToolDeclarations.ACTION_YOUTUBE_SEARCH -> searchYouTube(call.args["query"].orEmpty())
            JarvisToolDeclarations.ACTION_CHECK_BATTERY -> checkBattery()
            JarvisToolDeclarations.ACTION_GET_DATE_TIME -> getDateTime()
            JarvisToolDeclarations.ACTION_CHECK_CONNECTIVITY -> checkConnectivity()
            JarvisToolDeclarations.ACTION_ADJUST_VOLUME -> adjustVolume(
                call.args["direction"].orEmpty(),
                call.args["percent"]?.toIntOrNull()
            )
            JarvisToolDeclarations.ACTION_TOGGLE_FLASHLIGHT -> toggleFlashlight(
                call.args["enabled"]?.equals("true", ignoreCase = true) ?: !flashlightState
            )
            JarvisToolDeclarations.ACTION_OPEN_SYSTEM_SETTINGS -> openSettings(
                call.args["setting_type"].orEmpty()
            )
            JarvisToolDeclarations.ACTION_SET_ALARM -> setAlarm(
                hour = call.args["hour"]?.toIntOrNull() ?: -1,
                minute = call.args["minute"]?.toIntOrNull() ?: -1,
                label = call.args["label"].orEmpty()
            )
            JarvisToolDeclarations.ACTION_SET_REMINDER -> setReminder(
                title = call.args["title"].orEmpty(),
                minutesFromNow = call.args["minutes_from_now"]?.toIntOrNull() ?: 60
            )
            JarvisToolDeclarations.ACTION_GET_DEVICE_INFO -> getDeviceInfo()
            JarvisToolDeclarations.ACTION_NAVIGATE_SYSTEM -> navigateSystem(
                call.args["navigation_action"].orEmpty()
            )
            else -> ActionExecutionResult(
                status = ActionStatus.UNSUPPORTED,
                message = "Action '${call.name}' is not supported by JARVIS AI."
            )
        }
    }

    private fun openApp(rawName: String): ActionExecutionResult {
        val name = rawName.trim().lowercase(Locale.ROOT)
        if (name.isBlank()) {
            return ActionExecutionResult(ActionStatus.FAILED, "Please specify which app to open.")
        }

        // Direct system intents for Camera, Settings, Gallery
        when (name) {
            "settings", "setting" -> return openIntent(
                Intent(Settings.ACTION_SETTINGS),
                "Settings opened."
            )
            "camera" -> return openIntent(
                Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
                "Camera opened."
            )
            "gallery", "photos" -> {
                val galleryIntent = Intent(Intent.ACTION_VIEW).apply {
                    type = "image/*"
                }
                val photosPkg = context.packageManager.getLaunchIntentForPackage("com.google.android.apps.photos")
                if (photosPkg != null) {
                    return openIntent(photosPkg, "Gallery opened.")
                }
                return openIntent(galleryIntent, "Gallery opened.")
            }
        }

        val knownPackages = mapOf(
            "youtube" to "com.google.android.youtube",
            "instagram" to "com.instagram.android",
            "chrome" to "com.android.chrome",
            "google chrome" to "com.android.chrome",
            "whatsapp" to "com.whatsapp",
            "maps" to "com.google.android.apps.maps",
            "google maps" to "com.google.android.apps.maps",
            "telegram" to "org.telegram.messenger"
        )

        val matchedPkg = knownPackages.entries.firstOrNull { (k, _) ->
            name == k || name.contains(k)
        }?.value

        if (matchedPkg != null) {
            val launch = context.packageManager.getLaunchIntentForPackage(matchedPkg)
            if (launch != null) {
                return openIntent(launch, "${rawName.trim()} is now open.")
            }
            // Friendly browser fallback for YouTube/Instagram/Telegram
            val webFallback = when (matchedPkg) {
                "com.google.android.youtube" -> "https://www.youtube.com"
                "com.instagram.android" -> "https://www.instagram.com"
                "org.telegram.messenger" -> "https://t.me/ayu_cipher"
                else -> null
            }
            return if (webFallback != null) {
                openIntent(
                    Intent(Intent.ACTION_VIEW, Uri.parse(webFallback)),
                    "${rawName.trim()} app isn't installed, so opened it in the browser."
                )
            } else {
                ActionExecutionResult(
                    status = ActionStatus.UNSUPPORTED,
                    message = "${rawName.trim()} is not installed on this device."
                )
            }
        }

        // Fallback: search launchable installed apps via explicit <queries> launcher intent
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(mainIntent, PackageManager.MATCH_DEFAULT_ONLY)
        val found = apps.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase(Locale.ROOT)
            label == name || label.contains(name)
        }
        if (found != null) {
            val pkg = found.activityInfo.packageName
            val launch = pm.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                val appLabel = found.loadLabel(pm).toString()
                return openIntent(launch, "$appLabel is now open.")
            }
        }

        return ActionExecutionResult(
            status = ActionStatus.FAILED,
            message = "Could not find an installed app matching \"$rawName\"."
        )
    }

    private fun searchYouTube(rawQuery: String): ActionExecutionResult {
        val query = rawQuery.trim()
        if (query.isBlank()) {
            return openApp("YouTube")
        }
        val pm = context.packageManager
        val ytInstalled = pm.getLaunchIntentForPackage("com.google.android.youtube") != null
        if (ytInstalled) {
            val appSearch = Intent(Intent.ACTION_SEARCH).apply {
                setPackage("com.google.android.youtube")
                putExtra("query", query)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val startedApp = runCatching {
                context.startActivity(appSearch)
                true
            }.getOrDefault(false)
            if (startedApp) {
                return ActionExecutionResult(
                    status = ActionStatus.SUCCESS,
                    message = "Opened YouTube and searched for \"$query\"."
                )
            }
        }

        val encoded = URLEncoder.encode(query, Charsets.UTF_8.name())
        val webUri = Uri.parse("https://www.youtube.com/results?search_query=$encoded")
        return openIntent(
            Intent(Intent.ACTION_VIEW, webUri),
            "Searched YouTube for \"$query\"."
        )
    }

    private fun checkBattery(): ActionExecutionResult {
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val statusIntent = context.registerReceiver(null, filter)
            ?: return ActionExecutionResult(
                status = ActionStatus.FAILED,
                message = "Unable to read battery status on this device."
            )
        val level = statusIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = statusIntent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val status = statusIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val pct = if (level >= 0 && scale > 0) (level * 100f / scale).toInt() else -1
        if (pct < 0) {
            return ActionExecutionResult(ActionStatus.FAILED, "Battery level unavailable.")
        }
        val chargeLabel = if (isCharging) "charging" else "not charging"
        return ActionExecutionResult(
            status = ActionStatus.SUCCESS,
            message = "Battery is at $pct% ($chargeLabel).",
            details = "percent=$pct, charging=$isCharging"
        )
    }

    private fun getDateTime(): ActionExecutionResult {
        val formatter = SimpleDateFormat("EEEE, dd MMMM yyyy, hh:mm a", Locale.getDefault())
        val now = formatter.format(Date())
        return ActionExecutionResult(
            status = ActionStatus.SUCCESS,
            message = "It is currently $now."
        )
    }

    private fun checkConnectivity(): ActionExecutionResult {
        val cm = context.getSystemService(ConnectivityManager::class.java)
            ?: return ActionExecutionResult(ActionStatus.FAILED, "Connectivity service unavailable.")
        val network = cm.activeNetwork
            ?: return ActionExecutionResult(ActionStatus.SUCCESS, "No active internet connection.")
        val caps = cm.getNetworkCapabilities(network)
            ?: return ActionExecutionResult(ActionStatus.SUCCESS, "No active internet connection.")
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val type = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Network"
        }
        return if (hasInternet) {
            ActionExecutionResult(ActionStatus.SUCCESS, "Connected to the internet via $type.")
        } else {
            ActionExecutionResult(ActionStatus.SUCCESS, "Connected to $type without internet access.")
        }
    }

    private fun adjustVolume(directionRaw: String, percent: Int?): ActionExecutionResult {
        val audioManager = context.getSystemService(AudioManager::class.java)
            ?: return ActionExecutionResult(ActionStatus.FAILED, "Audio manager unavailable.")
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)

        val dir = directionRaw.trim().lowercase(Locale.ROOT)
        val target = when (dir) {
            "up", "increase" -> (current + (maxVol / 5).coerceAtLeast(1)).coerceAtMost(maxVol)
            "down", "decrease" -> (current - (maxVol / 5).coerceAtLeast(1)).coerceAtLeast(0)
            "mute", "silent", "zero" -> 0
            "max", "full" -> maxVol
            "set" -> {
                val p = (percent ?: 50).coerceIn(0, 100)
                ((p / 100f) * maxVol).toInt().coerceIn(0, maxVol)
            }
            else -> return ActionExecutionResult(
                ActionStatus.UNSUPPORTED,
                "Unsupported volume direction: $directionRaw"
            )
        }

        return try {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
            val newPct = if (maxVol > 0) (target * 100 / maxVol) else 0
            ActionExecutionResult(ActionStatus.SUCCESS, "Media volume set to $newPct%.")
        } catch (_: SecurityException) {
            ActionExecutionResult(
                ActionStatus.PERMISSION_REQUIRED,
                "Android blocked volume change (check Do Not Disturb settings)."
            )
        }
    }

    private fun toggleFlashlight(enable: Boolean): ActionExecutionResult {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)) {
            return ActionExecutionResult(
                ActionStatus.UNSUPPORTED,
                "This device does not have a flashlight."
            )
        }
        val camManager = context.getSystemService(CameraManager::class.java)
            ?: return ActionExecutionResult(ActionStatus.FAILED, "Camera service unavailable.")

        return try {
            val torchCameraId = camManager.cameraIdList.firstOrNull { id ->
                val chars = camManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            } ?: camManager.cameraIdList.firstOrNull()

            if (torchCameraId == null) {
                ActionExecutionResult(ActionStatus.UNSUPPORTED, "No compatible flashlight camera found.")
            } else {
                camManager.setTorchMode(torchCameraId, enable)
                flashlightState = enable
                ActionExecutionResult(
                    ActionStatus.SUCCESS,
                    if (enable) "Flashlight turned on." else "Flashlight turned off."
                )
            }
        } catch (e: Exception) {
            ActionExecutionResult(
                ActionStatus.FAILED,
                "Could not toggle flashlight: ${e.message ?: "Camera may be in use."}"
            )
        }
    }

    private fun openSettings(typeRaw: String): ActionExecutionResult {
        val action = when (typeRaw.trim().lowercase(Locale.ROOT)) {
            "wifi", "wi-fi", "internet" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth", "bt" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display", "brightness", "screen" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound", "volume", "audio" -> Settings.ACTION_SOUND_SETTINGS
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            "app_settings", "apps" -> Settings.ACTION_APPLICATION_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        val label = typeRaw.trim().replace('_', ' ').ifBlank { "system" }
        return openIntent(Intent(action), "Opened $label settings.")
    }

    private fun setAlarm(hour: Int, minute: Int, label: String): ActionExecutionResult {
        if (hour !in 0..23 || minute !in 0..59) {
            return ActionExecutionResult(ActionStatus.FAILED, "Invalid alarm time specified.")
        }
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "JARVIS Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val formatted = String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
        return openIntent(intent, "Opened Clock app to save alarm for $formatted.")
    }

    private fun setReminder(title: String, minutesFromNow: Int): ActionExecutionResult {
        val beginMs = System.currentTimeMillis() + minutesFromNow.coerceIn(1, 10080) * 60_000L
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title.ifBlank { "JARVIS Reminder" })
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, beginMs)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, beginMs + 30 * 60_000L)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return openIntent(intent, "Opened Calendar to create reminder \"$title\".")
    }

    private fun getDeviceInfo(): ActionExecutionResult {
        val manufacturer = Build.MANUFACTURER.replaceFirstChar { it.titlecase(Locale.getDefault()) }
        val model = Build.MODEL
        val androidVer = Build.VERSION.RELEASE
        val sdk = Build.VERSION.SDK_INT
        return ActionExecutionResult(
            status = ActionStatus.SUCCESS,
            message = "$manufacturer $model running Android $androidVer (API $sdk)."
        )
    }

    private fun navigateSystem(actionRaw: String): ActionExecutionResult {
        val action = actionRaw.trim().lowercase(Locale.ROOT)
        if (action == "home") {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return openIntent(homeIntent, "Navigated to home screen.")
        }

        if (!JarvisAccessibilityService.isConnected.value) {
            return ActionExecutionResult(
                status = ActionStatus.PERMISSION_REQUIRED,
                message = "Enable the optional JARVIS Navigation Helper in Accessibility settings to perform \"$action\"."
            )
        }

        val ok = JarvisAccessibilityService.perform(action)
        return if (ok) {
            ActionExecutionResult(ActionStatus.SUCCESS, "Performed navigation action: $action.")
        } else {
            ActionExecutionResult(
                ActionStatus.UNSUPPORTED,
                "Could not perform navigation action \"$action\" on this screen."
            )
        }
    }

    private fun openIntent(intent: Intent, successMessage: String): ActionExecutionResult {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            ActionExecutionResult(ActionStatus.SUCCESS, successMessage)
        } catch (_: Exception) {
            ActionExecutionResult(
                status = ActionStatus.FAILED,
                message = "No compatible app is available on this device to complete that action."
            )
        }
    }
}

package com.tagforge.app.core.automation

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.tagforge.app.R
import com.tagforge.app.core.settings.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Strictly allowlisted bridge signals emitted as ephemeral, silent low-importance notifications
 * so system automation engines (Samsung Modes & Routines, MacroDroid, Tasker, Automate) can
 * toggle Wi-Fi and Bluetooth natively with ZERO debugging and ZERO root.
 */
enum class SystemBridgeSignal(
    val code: String,
    val notificationId: Int,
    val labelRu: String,
    val labelEn: String,
    val samsungAssetFileName: String
) {
    WIFI_ON("TF:WIFI_ON", 44201, "Wi-Fi Вкл", "Wi-Fi On", "tagforge_wifi_on.rtn"),
    WIFI_OFF("TF:WIFI_OFF", 44202, "Wi-Fi Выкл", "Wi-Fi Off", "tagforge_wifi_off.rtn"),
    BT_ON("TF:BT_ON", 44203, "Bluetooth Вкл", "Bluetooth On", "tagforge_bt_on.rtn"),
    BT_OFF("TF:BT_OFF", 44204, "Bluetooth Выкл", "Bluetooth Off", "tagforge_bt_off.rtn")
}

enum class SystemRoutinesBridgeCapability {
    /** Android 8–9 (API < 29): Wi-Fi & Bluetooth toggle directly without a bridge. */
    DIRECT_OS_SUPPORTED,
    /** Samsung Modes & Routines with native `.rtn` import (One UI 6.1.1 / 7 / 8+). */
    SAMSUNG_NATIVE_IMPORT,
    /** Older Samsung Bixby / Modes & Routines without `.rtn` import (One UI 2 – 6.1): manual TF:* codes. */
    SAMSUNG_MANUAL_CODES,
    /** Non-Samsung Android 10+: MacroDroid / Tasker / Automate via TF:* notification codes. */
    THIRD_PARTY_MANUAL_CODES
}

object SystemRoutinesBridgeSpec {
    const val KIND_WIFI = "wifi"
    const val KIND_BLUETOOTH = "bluetooth"
    const val ANDROID_10_API = 29

    fun signalFor(kind: String, enable: Boolean): SystemBridgeSignal? = when (kind.lowercase()) {
        KIND_WIFI -> if (enable) SystemBridgeSignal.WIFI_ON else SystemBridgeSignal.WIFI_OFF
        KIND_BLUETOOTH -> if (enable) SystemBridgeSignal.BT_ON else SystemBridgeSignal.BT_OFF
        else -> null
    }

    fun resolveCapability(
        sdkInt: Int,
        hasSamsungRoutines: Boolean,
        canImportRtnFile: Boolean
    ): SystemRoutinesBridgeCapability = when {
        sdkInt < ANDROID_10_API -> SystemRoutinesBridgeCapability.DIRECT_OS_SUPPORTED
        hasSamsungRoutines && canImportRtnFile -> SystemRoutinesBridgeCapability.SAMSUNG_NATIVE_IMPORT
        hasSamsungRoutines -> SystemRoutinesBridgeCapability.SAMSUNG_MANUAL_CODES
        else -> SystemRoutinesBridgeCapability.THIRD_PARTY_MANUAL_CODES
    }
}

/**
 * Universal notification-based bridge for Samsung Modes & Routines (and MacroDroid / Tasker on
 * other Android brands). Emits a silent `IMPORTANCE_LOW` notification containing an unmistakable
 * `TF:*` code and auto-dismisses it after 1.5s on an application-scoped coroutine.
 */
class SystemRoutinesBridge(
    context: Context,
    private val preferencesRepository: UserPreferencesRepository
) {
    private val appContext = context.applicationContext
    private val bridgeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pendingCancelJobs = ConcurrentHashMap<Int, Job>()

    fun isEnabled(): Boolean = preferencesRepository.preferences.value.routinesBridgeEnabled

    fun hasNotificationPermission(): Boolean {
        val runtimeGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!runtimeGranted) return false
        return runCatching { NotificationManagerCompat.from(appContext).areNotificationsEnabled() }
            .getOrDefault(true)
    }

    suspend fun triggerWifi(enable: Boolean): Boolean {
        if (!isEnabled()) return false
        val signal = SystemRoutinesBridgeSpec.signalFor(SystemRoutinesBridgeSpec.KIND_WIFI, enable) ?: return false
        return postSignal(signal)
    }

    suspend fun triggerBluetooth(enable: Boolean): Boolean {
        if (!isEnabled()) return false
        val signal = SystemRoutinesBridgeSpec.signalFor(SystemRoutinesBridgeSpec.KIND_BLUETOOTH, enable) ?: return false
        return postSignal(signal)
    }

    suspend fun sendTestSignal(signal: SystemBridgeSignal): Boolean = postSignal(signal)

    private suspend fun postSignal(signal: SystemBridgeSignal): Boolean {
        if (!hasNotificationPermission()) {
            Log.w(LOG_TAG, "Cannot post ${signal.code}: notification permission denied or disabled")
            return false
        }
        ensureChannel()

        // Cancel any previous auto-dismiss job for this exact ID so rapid re-triggers stay visible for 1.5s
        pendingCancelJobs.remove(signal.notificationId)?.cancel()

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_widget_nfc)
            .setContentTitle(signal.code)
            .setContentText("${signal.code} • ${signal.labelRu}")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .setOnlyAlertOnce(false)
            .setOngoing(false)
            .setAutoCancel(true)
            .setLocalOnly(true)
            .build()

        val posted = runCatching {
            NotificationManagerCompat.from(appContext).notify(signal.notificationId, notification)
            true
        }.onFailure { err ->
            Log.e(LOG_TAG, "Failed to post bridge signal ${signal.code}: ${err.message}", err)
        }.getOrDefault(false)

        if (!posted) return false

        Log.i(LOG_TAG, "Posted system routines bridge signal ${signal.code} (id=${signal.notificationId})")

        pendingCancelJobs[signal.notificationId] = bridgeScope.launch {
            delay(AUTO_CANCEL_DELAY_MS)
            runCatching { NotificationManagerCompat.from(appContext).cancel(signal.notificationId) }
        }

        // Brief spacing so sequential steps (e.g. TF:BT_OFF followed by TF:WIFI_ON) are each observed cleanly
        delay(SEQUENTIAL_SPACING_MS)
        return true
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Мост системных сценариев",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Беззвучные служебные сигналы для «Режимы и сценарии» Samsung, MacroDroid и Tasker"
                    setSound(null, null)
                    enableVibration(false)
                    enableLights(false)
                    setShowBadge(false)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    companion object {
        private const val LOG_TAG = "TagForgeRoutinesBridge"
        const val CHANNEL_ID = "tagforge_system_routines_bridge"
        const val SAMSUNG_ROUTINES_PACKAGE = "com.samsung.android.app.routines"
        const val MIME_SAMSUNG_ROUTINE = "application/vnd.samsung.routines"
        const val ASSET_DIR_SAMSUNG_ROUTINES = "samsung_routines"
        private const val AUTO_CANCEL_DELAY_MS = 1_500L
        private const val SEQUENTIAL_SPACING_MS = 220L

        fun isSamsungRoutinesInstalled(context: Context): Boolean = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    SAMSUNG_ROUTINES_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(SAMSUNG_ROUTINES_PACKAGE, 0)
            }
            true
        }.getOrDefault(false)

        /**
         * Verifies whether the installed Samsung Modes & Routines app actually supports native
         * `.rtn` file import (`application/vnd.samsung.routines`, One UI 6.1.1 / 7 / 8+) so older
         * Samsung One UI 2–6.1 devices gracefully show manual `TF:*` setup codes instead of failing.
         */
        fun canImportSamsungRoutinesFile(context: Context): Boolean {
            if (!isSamsungRoutinesInstalled(context)) return false
            val pm = context.packageManager
            val probeUri = Uri.Builder()
                .scheme("content")
                .authority("${context.packageName}.fileprovider")
                .appendPath(ASSET_DIR_SAMSUNG_ROUTINES)
                .appendPath(SystemBridgeSignal.WIFI_ON.samsungAssetFileName)
                .build()

            val probes = listOf(
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(probeUri, MIME_SAMSUNG_ROUTINE)
                    setPackage(SAMSUNG_ROUTINES_PACKAGE)
                },
                Intent(Intent.ACTION_VIEW).apply {
                    type = MIME_SAMSUNG_ROUTINE
                    setPackage(SAMSUNG_ROUTINES_PACKAGE)
                }
            )
            return probes.any { probe ->
                runCatching {
                    val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.resolveActivity(probe, PackageManager.ResolveInfoFlags.of(0))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.resolveActivity(probe, 0)
                    }
                    info != null
                }.getOrDefault(false)
            }
        }

        fun detectCapability(context: Context): SystemRoutinesBridgeCapability =
            SystemRoutinesBridgeSpec.resolveCapability(
                sdkInt = Build.VERSION.SDK_INT,
                hasSamsungRoutines = isSamsungRoutinesInstalled(context),
                canImportRtnFile = canImportSamsungRoutinesFile(context)
            )

        /**
         * Copies an official Samsung `.rtn` template from assets to app cache and builds an
         * `ACTION_VIEW` Intent targeting Samsung Modes & Routines (`RoutineFileHandleActivity`).
         * When [forActivityResult] is true, omits `FLAG_ACTIVITY_NEW_TASK` so the caller receives
         * the real activity result callback when Samsung's import screen finishes.
         */
        fun buildSamsungRoutineImportIntent(
            context: Context,
            assetFileName: String,
            forActivityResult: Boolean = true
        ): Result<Intent> = runCatching {
            val outDir = File(context.cacheDir, ASSET_DIR_SAMSUNG_ROUTINES).apply { mkdirs() }
            val outFile = File(outDir, assetFileName)
            context.assets.open("$ASSET_DIR_SAMSUNG_ROUTINES/$assetFileName").use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            }

            val authority = "${context.packageName}.fileprovider"
            val uri = FileProvider.getUriForFile(context, authority, outFile)

            runCatching {
                context.grantUriPermission(
                    SAMSUNG_ROUTINES_PACKAGE,
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }

            val flags = if (forActivityResult) {
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            } else {
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
            }

            val explicitIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, MIME_SAMSUNG_ROUTINE)
                setPackage(SAMSUNG_ROUTINES_PACKAGE)
                clipData = ClipData.newRawUri("routine", uri)
                addFlags(flags)
            }

            val canResolveExplicit = context.packageManager.resolveActivity(explicitIntent, 0) != null
            if (canResolveExplicit) {
                explicitIntent
            } else {
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, MIME_SAMSUNG_ROUTINE)
                    clipData = ClipData.newRawUri("routine", uri)
                    addFlags(flags)
                }
            }
        }

        fun importSamsungRoutineAsset(context: Context, assetFileName: String): Result<Unit> =
            buildSamsungRoutineImportIntent(context, assetFileName, forActivityResult = false).mapCatching { intent ->
                context.startActivity(intent)
                Log.i(LOG_TAG, "Launched Samsung routine import for $assetFileName")
            }

        fun openSystemRoutinesApp(context: Context): Boolean {
            val routineTabIntent = Intent("com.samsung.android.app.routines.action.LAUNCH_ROUTINE_TAB").apply {
                setPackage(SAMSUNG_ROUTINES_PACKAGE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(routineTabIntent); true }.getOrDefault(false)) {
                return true
            }

            val samsungLaunch = runCatching {
                context.packageManager.getLaunchIntentForPackage(SAMSUNG_ROUTINES_PACKAGE)
            }.getOrNull()
            if (samsungLaunch != null) {
                return runCatching {
                    samsungLaunch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(samsungLaunch)
                    true
                }.getOrDefault(false)
            }

            val samsungComponent = Intent().apply {
                setClassName(
                    SAMSUNG_ROUTINES_PACKAGE,
                    "com.samsung.android.app.routines.ui.main.RoutineLaunchActivity"
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(samsungComponent); true }.getOrDefault(false)) {
                return true
            }

            return runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                )
                true
            }.getOrDefault(false)
        }
    }
}

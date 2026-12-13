package com.tagforge.app.core.smarthome

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest
import java.util.Locale

data class NativeYandexAppMatch(
    val packageName: String,
    val appLabel: String,
    val loginSdkVersion: Int = 0,
    val amVersion: Float = 0f,
    val amInternalVersion: Int = 0
)

data class AppSigningFingerprints(
    val sha1: String,
    val sha256: String
)

sealed interface NativeYandexLoginResult {
    data class Success(val token: String) : NativeYandexLoginResult
    data object Cancelled : NativeYandexLoginResult
    data class Failure(val reason: String) : NativeYandexLoginResult
}

/**
 * Bridges TagForge with officially signed Yandex ecosystem apps installed on the device
 * (Yandex, Yandex Browser, Alice Smart Home, Navigator, Music, Go, etc.) using the
 * documented Apache-2.0 Yandex AuthSDK native login protocol (`com.yandex.auth.action.YA_SDK_LOGIN`)
 * and official Yandex signing-certificate SHA-1 verification.
 *
 * Supports both compile-time `BuildConfig.YANDEX_OAUTH_CLIENT_ID` via `YandexAuthSdk.contract`
 * and runtime user-supplied Client IDs via `com.yandex.auth.action.YA_SDK_LOGIN`.
 */
object YandexNativeAuthBridge {

    const val ACTION_YA_SDK_LOGIN = "com.yandex.auth.action.YA_SDK_LOGIN"
    const val YANDEX_SIGNING_SHA1 = "5D224274D9377C35DA777AD934C65C8CCA6E7A20"

    const val EXTRA_CLIENT_ID = "com.yandex.auth.CLIENT_ID"
    const val EXTRA_USE_TESTING_ENV = "com.yandex.auth.USE_TESTING_ENV"
    const val EXTRA_FORCE_CONFIRM = "com.yandex.auth.FORCE_CONFIRM"

    const val EXTRA_OAUTH_TOKEN = "com.yandex.auth.EXTRA_OAUTH_TOKEN"
    const val EXTRA_OAUTH_TOKEN_ERROR = "com.yandex.auth.OAUTH_TOKEN_ERROR"
    const val EXTRA_OAUTH_TOKEN_ERROR_MESSAGES = "com.yandex.auth.OAUTH_TOKEN_ERROR_MESSAGES"

    private const val META_SDK_VERSION = "com.yandex.auth.LOGIN_SDK_VERSION"
    private const val META_AM_VERSION = "com.yandex.auth.VERSION"
    private const val META_AM_INTERNAL_VERSION = "com.yandex.auth.INTERNAL_VERSION"

    fun findVerifiedYandexApp(context: Context): NativeYandexAppMatch? = runCatching {
        val pm = context.packageManager
        val probeIntent = Intent(ACTION_YA_SDK_LOGIN)
        val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                probeIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(probeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }

        val candidates = activities
            .mapNotNull { it.activityInfo?.packageName }
            .distinct()
            .filter { it != context.packageName }
            .mapNotNull { pkg ->
                if (!hasOfficialYandexSignature(pm, pkg)) return@mapNotNull null
                val appInfo = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getApplicationInfo(
                            pkg,
                            PackageManager.ApplicationInfoFlags.of(PackageManager.GET_META_DATA.toLong())
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getApplicationInfo(pkg, PackageManager.GET_META_DATA)
                    }
                }.getOrNull() ?: return@mapNotNull null

                val meta = appInfo.metaData
                val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg)
                NativeYandexAppMatch(
                    packageName = pkg,
                    appLabel = label,
                    loginSdkVersion = meta?.getInt(META_SDK_VERSION, 0) ?: 0,
                    amVersion = meta?.getFloat(META_AM_VERSION, 0f) ?: 0f,
                    amInternalVersion = meta?.getInt(META_AM_INTERNAL_VERSION, 0) ?: 0
                )
            }

        selectBestYandexApp(candidates)
    }.getOrNull()

    internal fun selectBestYandexApp(candidates: List<NativeYandexAppMatch>): NativeYandexAppMatch? =
        candidates.maxWithOrNull(
            compareBy<NativeYandexAppMatch>(
                { it.loginSdkVersion },
                { it.amVersion },
                { it.amInternalVersion },
                { it.packageName }
            )
        )

    fun buildNativeLoginIntent(packageName: String, clientId: String): Intent =
        Intent(ACTION_YA_SDK_LOGIN).apply {
            setPackage(packageName)
            putExtra(EXTRA_CLIENT_ID, clientId.trim())
            putExtra(EXTRA_USE_TESTING_ENV, false)
            putExtra(EXTRA_FORCE_CONFIRM, true)
        }

    fun parseNativeActivityResult(resultCode: Int, data: Intent?): NativeYandexLoginResult {
        if (data == null) {
            return NativeYandexLoginResult.Cancelled
        }
        val isError = data.getBooleanExtra(EXTRA_OAUTH_TOKEN_ERROR, false)
        val errorMessages = data.getStringArrayExtra(EXTRA_OAUTH_TOKEN_ERROR_MESSAGES)
        if (isError || !errorMessages.isNullOrEmpty()) {
            return parseNativeResultFields(
                isError = true,
                errorMessages = errorMessages,
                token = null
            )
        }
        if (resultCode == Activity.RESULT_CANCELED) {
            return NativeYandexLoginResult.Cancelled
        }
        return parseNativeResultFields(
            isError = false,
            errorMessages = null,
            token = data.getStringExtra(EXTRA_OAUTH_TOKEN)
        )
    }

    internal fun parseNativeResultFields(
        isError: Boolean,
        errorMessages: Array<String>?,
        token: String?
    ): NativeYandexLoginResult {
        if (isError) {
            val messages = errorMessages
                ?.filter { it.isNotBlank() }
                ?.joinToString("; ")
                .orEmpty()
            return NativeYandexLoginResult.Failure(
                messages.ifBlank { "Yandex native login rejected client" }
            )
        }
        val cleaned = token?.trim().orEmpty()
        return if (cleaned.isNotEmpty()) {
            NativeYandexLoginResult.Success(cleaned)
        } else {
            NativeYandexLoginResult.Cancelled
        }
    }

    fun getAppSigningFingerprints(context: Context): AppSigningFingerprints? = runCatching {
        val signatures = readPackageSignatures(context.packageManager, context.packageName) ?: return null
        val certBytes = signatures.firstOrNull()?.toByteArray() ?: return null
        AppSigningFingerprints(
            sha1 = formatFingerprint(certBytes, "SHA-1"),
            sha256 = formatFingerprint(certBytes, "SHA-256")
        )
    }.getOrNull()

    private fun hasOfficialYandexSignature(pm: PackageManager, packageName: String): Boolean {
        val signatures = readPackageSignatures(pm, packageName) ?: return false
        return signatures.any { sig ->
            sha1Hex(sig.toByteArray()).equals(YANDEX_SIGNING_SHA1, ignoreCase = true)
        }
    }

    private fun readPackageSignatures(pm: PackageManager, packageName: String) = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            }
            val signingInfo = pkgInfo.signingInfo ?: return null
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES).signatures
        }
    }.getOrNull()

    internal fun sha1Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(bytes)
        return buildString(digest.size * 2) {
            for (b in digest) {
                append(String.format(Locale.US, "%02X", b))
            }
        }
    }

    internal fun formatFingerprint(bytes: ByteArray, algorithm: String): String {
        val digest = MessageDigest.getInstance(algorithm).digest(bytes)
        return digest.joinToString(":") { b -> String.format(Locale.US, "%02X", b) }
    }
}

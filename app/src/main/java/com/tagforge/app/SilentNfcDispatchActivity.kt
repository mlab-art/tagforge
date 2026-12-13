package com.tagforge.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.nfc.NdefMessage
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.tagforge.app.core.automation.ScenarioExecutionResult
import com.tagforge.app.core.settings.AppLanguage
import com.tagforge.app.widget.TagForgeGlanceWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Pure helper for formatting concise silent-execution status toasts.
 */
object SilentScenarioToastFormatter {

    fun format(results: List<ScenarioExecutionResult>, lang: AppLanguage): String {
        if (results.isEmpty()) return ""
        val first = results.first()
        val allOk = results.all { it.allSucceeded }
        if (allOk) {
            val detail = first.stepResults.firstOrNull { it.detail.isNotBlank() }?.detail
            return if (results.size == 1 && !detail.isNullOrBlank()) {
                "✓ ${first.scenarioName}: $detail"
            } else {
                val names = results.joinToString(", ") { it.scenarioName }
                if (lang == AppLanguage.ENGLISH) "✓ Executed: $names" else "✓ Выполнено: $names"
            }
        }
        val failedStep = results.flatMap { it.stepResults }.firstOrNull { !it.success }
        val errDetail = failedStep?.detail?.takeIf { it.isNotBlank() }
            ?: if (lang == AppLanguage.ENGLISH) "Check TagForge for details" else "Откройте TagForge для подробностей"
        return "⚠ ${first.scenarioName}: $errDetail"
    }
}

/**
 * Invisible, no-animation, excluded-from-recents trampoline Activity that receives background
 * NFC tags (`application/vnd.tagforge.scenario` & `TECH_DISCOVERED`) and Glance widget silent
 * scenario launches when TagForge is closed or minimized.
 *
 * - Runs matching automation scenarios silently while keeping foreground Activity BAL privilege
 *   for LaunchApp / OpenUrl / system panels, then shows a brief confirmation Toast and exits cleanly.
 * - Falls back to opening [MainActivity] on the Scanner tab when a non-scenario NFC tag is tapped,
 *   or when the user disabled silent background launch in Settings.
 */
class SilentNfcDispatchActivity : ComponentActivity() {

    private val appContainer: AppContainer
        get() = (application as TagForgeApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        disableWindowTransition()
        super.onCreate(savedInstanceState)
        handleDispatchIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDispatchIntent(intent)
    }

    private fun handleDispatchIntent(incoming: Intent?) {
        if (incoming == null || (incoming.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) {
            finishSilently()
            return
        }

        val prefs = appContainer.userPreferences.preferences.value
        val silentEnabled = prefs.silentBackgroundScenarios
        val lang = prefs.language

        // 1. Pinned scenario tapped directly on the Home Screen Glance Widget
        val widgetScenarioId = incoming.getLongExtra(EXTRA_SILENT_SCENARIO_ID, -1L)
        if (widgetScenarioId > 0L) {
            if (!silentEnabled) {
                openMainWithScenarioId(widgetScenarioId)
                finishSilently()
                return
            }
            lifecycleScope.launch {
                val result = withTimeoutOrNull(EXECUTION_TIMEOUT_MS) {
                    appContainer.automationEngine.executeScenarioById(widgetScenarioId)
                }
                if (result != null) {
                    appContainer.nfcController.vibrateResult(success = result.allSucceeded)
                    withContext(Dispatchers.IO) {
                        TagForgeGlanceWidget.requestUpdate(applicationContext)
                    }
                    val toastText = SilentScenarioToastFormatter.format(listOf(result), lang)
                    if (toastText.isNotBlank()) {
                        Toast.makeText(applicationContext, toastText, Toast.LENGTH_SHORT).show()
                    }
                }
                finishSilently()
            }
            return
        }

        // 2. Background NFC tag discovery (NDEF_DISCOVERED / TECH_DISCOVERED / TAG_DISCOVERED)
        val action = incoming.action
        if (action == NfcAdapter.ACTION_NDEF_DISCOVERED ||
            action == NfcAdapter.ACTION_TECH_DISCOVERED ||
            action == NfcAdapter.ACTION_TAG_DISCOVERED
        ) {
            val tag = extractTag(incoming)
            if (tag == null) {
                finishSilently()
                return
            }
            val fallbackNdef = extractFirstNdefMessage(incoming)

            if (!silentEnabled) {
                forwardTagToMainActivity(incoming)
                finishSilently()
                return
            }

            lifecycleScope.launch {
                val outcome = withTimeoutOrNull(EXECUTION_TIMEOUT_MS) {
                    appContainer.nfcController.processBackgroundTag(
                        tag = tag,
                        fallbackNdefMessage = fallbackNdef
                    )
                }
                if (outcome != null && outcome.executionResults.isNotEmpty()) {
                    withContext(Dispatchers.IO) {
                        TagForgeGlanceWidget.requestUpdate(applicationContext)
                    }
                    val toastText = SilentScenarioToastFormatter.format(outcome.executionResults, lang)
                    if (toastText.isNotBlank()) {
                        Toast.makeText(applicationContext, toastText, Toast.LENGTH_SHORT).show()
                    }
                } else {
                    // Non-scenario tag (e.g. blank tag or card to inspect) -> open TagForge Scanner cleanly
                    openMainOnInspectedScanner()
                }
                finishSilently()
            }
            return
        }

        finishSilently()
    }

    private fun extractTag(intent: Intent): Tag? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
        }

    private fun extractFirstNdefMessage(intent: Intent): NdefMessage? {
        val rawMessages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, NdefMessage::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES)
        }
        return rawMessages?.firstOrNull() as? NdefMessage
    }

    private fun openMainOnInspectedScanner() {
        val intent = Intent(this, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            putExtra(MainActivity.EXTRA_OPEN_INSPECTED_SCANNER, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(intent)
    }

    private fun openMainWithScenarioId(scenarioId: Long) {
        val intent = Intent(this, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = android.net.Uri.parse("tagforge://open?tab=scenarios&runId=$scenarioId")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(intent)
    }

    private fun forwardTagToMainActivity(source: Intent) {
        val forward = Intent(source).apply {
            setClass(this@SilentNfcDispatchActivity, MainActivity::class.java)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(forward)
    }

    private fun finishSilently() {
        runCatching { finishAndRemoveTask() }.onFailure { finish() }
        disableWindowTransition()
    }

    private fun disableWindowTransition() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    companion object {
        const val ACTION_SILENT_RUN_SCENARIO = "com.tagforge.app.ACTION_SILENT_RUN_SCENARIO"
        const val EXTRA_SILENT_SCENARIO_ID = "extra_silent_scenario_id"
        private const val EXECUTION_TIMEOUT_MS = 10_000L

        fun buildWidgetRunIntent(context: Context, scenarioId: Long): Intent =
            Intent(context, SilentNfcDispatchActivity::class.java).apply {
                action = ACTION_SILENT_RUN_SCENARIO
                putExtra(EXTRA_SILENT_SCENARIO_ID, scenarioId)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            }
    }
}

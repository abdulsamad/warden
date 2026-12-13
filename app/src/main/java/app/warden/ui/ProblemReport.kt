package app.warden.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import app.warden.AppConfig
import app.warden.MonitorState
import app.warden.Protection
import app.warden.R
import app.warden.SelfTestResult
import app.warden.TestOutcome

/*
 * Report a problem: opens the GitHub bug form with what Warden already knows filled in, so a report
 * from a phone we can't test on arrives with the details that explain it.
 *
 * Privacy: only the phone, Android version and Warden's own setup. Never the watched apps (their
 * names can show which bank someone uses), accessibility service names or the activity log. Warden
 * sends nothing itself (it has no INTERNET permission); the browser opens the form, and the user
 * reads all of it there before deciding to submit.
 *
 * The filled-in text is English on purpose: it is read by the maintainer, not shown in Warden.
 */

private const val NEW_ISSUE_URL = "https://github.com/abdulsamad/warden/issues/new"

/** Ids of the text fields in .github/ISSUE_TEMPLATE/bug_report.yml. GitHub fills them by id. */
private const val TEMPLATE = "bug_report.yml"
private const val FIELD_VERSION = "warden-version"
private const val FIELD_PHONE = "phone"
private const val FIELD_DETAILS = "details"

/** [selfTest]: the last self-test this process ran, [SelfTestUiState.Idle] if none. */
internal fun Context.openProblemReport(
    setup: SetupState,
    config: AppConfig,
    state: MonitorState,
    selfTest: SelfTestUiState,
) {
    val uri = Uri.parse(NEW_ISSUE_URL).buildUpon()
        .appendQueryParameter("template", TEMPLATE)
        .appendQueryParameter(FIELD_VERSION, appVersion())
        .appendQueryParameter(FIELD_PHONE, phoneDescription())
        .appendQueryParameter(FIELD_DETAILS, reportDetails(setup, config, state, selfTest))
        .build()
    val view = Intent(Intent.ACTION_VIEW, uri)
    // The default browser first: an installed GitHub app may claim github.com links and open its
    // own new issue screen, dropping the template and everything filled in. Without a default
    // browser (the resolver answers as "android"), any handler.
    val browser = packageManager
        .resolveActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://")), PackageManager.MATCH_DEFAULT_ONLY)
        ?.activityInfo?.packageName
        ?.takeIf { it != "android" }
    for (intent in listOfNotNull(browser?.let { Intent(view).setPackage(it) }, view)) {
        try {
            startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
            // try the next one
        }
    }
    Toast.makeText(this, R.string.report_no_browser, Toast.LENGTH_LONG).show()
}

private fun Context.appVersion(): String =
    runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: "unknown"

private fun phoneDescription(): String {
    val maker = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
    // Some makers already start the model with their name ("SM-S921B" doesn't, "OnePlus 12" does).
    val model = if (Build.MODEL.startsWith(Build.MANUFACTURER, ignoreCase = true)) Build.MODEL
    else "$maker ${Build.MODEL}"
    return "$model, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
}

private fun reportDetails(
    setup: SetupState,
    config: AppConfig,
    state: MonitorState,
    selfTest: SelfTestUiState,
): String = buildString {
    appendLine("Filled in by Warden. It doesn't name your apps.")
    appendLine()
    appendLine("- Monitor: ${monitorText(state)}")
    appendLine("- Apps to watch: ${config.targetPackages.size}")
    appendLine("- Switches off: ${managedText(config)}")
    appendLine("- Secure settings permission: ${if (setup.writeSecureSettings) "granted" else "not granted"}")
    appendLine("- Usage access: ${if (setup.usageAccess) "allowed" else "not allowed"}")
    appendLine("- Battery: ${batteryText(setup)}")
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        appendLine("- Pause app activity if unused: ${if (setup.keepsPermissionsWhenUnused) "off" else "on"}")
    }
    appendLine("- Notifications: ${if (setup.notificationsAllowed) "allowed" else "off"}")
    appendLine("- Self-test: ${selfTestText(selfTest)}")
    appendLine()
}

private fun monitorText(state: MonitorState): String = when (state) {
    MonitorState.Stopped -> "off"
    is MonitorState.Paused -> "paused"
    is MonitorState.Protecting -> buildString {
        append(if (state.leaving) "protecting an app, restoring soon" else "protecting an app")
        if (state.failed.isNotEmpty()) append("; couldn't switch off: ${names(state.failed)}")
    }
    is MonitorState.Watching -> buildString {
        append("watching")
        if (state.restoreFailed.isNotEmpty()) append("; last restore failed: ${names(state.restoreFailed)}")
    }
}

private fun managedText(config: AppConfig): String {
    val parts = buildList {
        if (config.manageUsbDebugging) add(name(Protection.USB_DEBUGGING))
        if (config.manageDevOptions) add(name(Protection.DEVELOPER_OPTIONS))
        if (config.manageAccessibility) {
            add(
                when {
                    config.accessibilityAll -> "accessibility (all services)"
                    config.accessibilityComponents.isEmpty() -> "accessibility (none chosen)"
                    else -> "accessibility (${config.accessibilityComponents.size} chosen)"
                },
            )
        }
    }
    return parts.joinToString().ifEmpty { "nothing" }
}

private fun batteryText(setup: SetupState): String = when {
    setup.backgroundRestricted -> "restricted"
    setup.batteryUnrestricted -> "unrestricted"
    else -> "optimized"
}

private fun selfTestText(state: SelfTestUiState): String = when (state) {
    is SelfTestUiState.Result -> resultText(state.result)
    SelfTestUiState.Failed -> "couldn't finish"
    SelfTestUiState.Idle, SelfTestUiState.Confirm, SelfTestUiState.Running -> "not run since Warden opened"
}

private fun resultText(result: SelfTestResult): String = when (result) {
    SelfTestResult.Busy -> "refused, a watched app was open"
    SelfTestResult.NoPermission -> "refused, no secure settings permission"
    is SelfTestResult.Completed -> Protection.entries.joinToString("; ") { p ->
        val outcome = when (result.outcomes[p] ?: TestOutcome.SKIPPED) {
            TestOutcome.OK -> "works"
            TestOutcome.SKIPPED -> "not managed"
            TestOutcome.ALREADY_OFF -> "already off"
            TestOutcome.DISABLE_FAILED -> "blocked turning it off"
            TestOutcome.RESTORE_FAILED -> "couldn't turn it back on"
        }
        "${name(p)}: $outcome"
    }
}

private fun names(protections: Set<Protection>): String =
    Protection.entries.filter { it in protections }.joinToString { name(it) }

private fun name(p: Protection): String = when (p) {
    Protection.USB_DEBUGGING -> "USB and wireless debugging"
    Protection.DEVELOPER_OPTIONS -> "Developer options"
    Protection.ACCESSIBILITY -> "accessibility"
}

/** True when the self-test found something this phone wouldn't let Warden do. */
internal fun SelfTestResult.Completed.hasFailure(): Boolean =
    outcomes.values.any { it == TestOutcome.DISABLE_FAILED || it == TestOutcome.RESTORE_FAILED }

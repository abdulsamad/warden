package app.warden.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import app.warden.R

/*
 * Links out of Warden. It has no INTERNET permission (a core promise), so anything that needs the
 * web, like reporting a problem or checking for a newer version, hands a link to the browser.
 */

/** GitHub redirects this to the newest release, so it never needs updating. */
private const val LATEST_RELEASE_URL = "https://github.com/abdulsamad/warden/releases/latest"

/**
 * Opens [uri] in the default browser first: an installed GitHub app may claim github.com links and
 * open its own screen instead, dropping a prefilled issue form. Without a default browser (the
 * resolver answers as "android"), any handler.
 */
internal fun Context.openInBrowser(uri: Uri) {
    val view = Intent(Intent.ACTION_VIEW, uri)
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
    Toast.makeText(this, R.string.no_browser, Toast.LENGTH_LONG).show()
}

/** Check for updates: the newest release on GitHub, to compare with [appVersion]. */
internal fun Context.openLatestRelease() = openInBrowser(Uri.parse(LATEST_RELEASE_URL))

internal fun Context.appVersion(): String =
    runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: "unknown"

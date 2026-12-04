package io.github.murrayb52.snapstash

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent

/** Where a scan button opens the page of a code it reads. */
enum class PageOpener(val label: String) {
    /** Firefox's in-app tab (a Custom Tab): Firefox's logins, saved cards and engine. */
    FIREFOX("Firefox"),

    /** SnapStash's own page view ([WebPageScreen]), with a Done button. */
    IN_APP("SnapStash"),
}

/**
 * The "Scanned pages" setting, and opening a page in Firefox's in-app tab.
 *
 * The tab runs on top of SnapStash, in SnapStash's own entry in recent apps. When it's closed
 * SnapStash comes back to the front and closes itself (see MainActivity), so closing the tab is
 * the only tap needed. If Firefox isn't installed, or won't open, the page opens in SnapStash.
 */
object ScanPages {
    private const val PREFS = "snapstash"
    private const val KEY_OPENER = "scan_page_opener"

    /** Release first, then Beta and Nightly. */
    private val FIREFOX_PACKAGES = listOf("org.mozilla.firefox", "org.mozilla.firefox_beta", "org.mozilla.fenix")

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun opener(context: Context): PageOpener =
        prefs(context).getString(KEY_OPENER, null)
            ?.let { saved -> PageOpener.entries.firstOrNull { it.name == saved } }
            ?: PageOpener.FIREFOX

    fun setOpener(context: Context, opener: PageOpener) {
        prefs(context).edit().putString(KEY_OPENER, opener.name).apply()
    }

    /** The installed Firefox that can show an in-app tab, or null if there isn't one. */
    fun firefoxPackage(context: Context): String? =
        CustomTabsClient.getPackageName(context, FIREFOX_PACKAGES, /* ignoreDefault = */ true)

    /**
     * Opens [url] in Firefox's in-app tab, on top of [activity] in the same task. Returns false,
     * having opened nothing, if Firefox isn't installed or wouldn't open it.
     */
    fun openInFirefox(activity: Activity, url: String): Boolean {
        val firefox = firefoxPackage(activity) ?: return false
        val tab = CustomTabsIntent.Builder()
            .setShowTitle(true)
            .setShareState(CustomTabsIntent.SHARE_STATE_OFF)
            .setDefaultColorSchemeParams(
                CustomTabColorSchemeParams.Builder().setToolbarColor(TOOLBAR).build()
            )
            .build()
        tab.intent.setPackage(firefox)
        return try {
            tab.launchUrl(activity, Uri.parse(url))
            true
        } catch (e: ActivityNotFoundException) {
            false
        } catch (e: SecurityException) {
            false
        }
    }

    /** Stash.Drawer, so the tab's bar matches SnapStash. */
    private const val TOOLBAR = 0xFF1C1F25.toInt()
}

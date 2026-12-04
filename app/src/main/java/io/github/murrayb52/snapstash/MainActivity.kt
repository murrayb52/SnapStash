package io.github.murrayb52.snapstash

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.CookieManager
import android.widget.Toast
import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {

    /** Id of the button whose camera is open, or null for the home screen. */
    private var cameraId by mutableStateOf<String?>(null)
    private var showSettings by mutableStateOf(false)
    /** A scan button's page, open over its scanner, or null while scanning. */
    private var webUrl by mutableStateOf<String?>(null)
    /** The code that opened [webUrl]; the scanner ignores it until it's out of the picture. */
    private var lastCode by mutableStateOf<String?>(null)
    /** A scanned page is open in Firefox's in-app tab, on top of this activity. */
    private var awaitingTab = false
    /** This activity has been hidden by that tab, so coming back to it means the tab was closed. */
    private var hiddenByTab = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Always dark, whatever the system theme: light status/navigation icons on the cabinet.
        enableEdgeToEdge(SystemBarStyle.dark(AndroidColor.TRANSPARENT), SystemBarStyle.dark(AndroidColor.TRANSPARENT))
        ButtonStore.init(this)

        // Android ended SnapStash while Firefox's tab was open; the tab has now been closed.
        if (savedInstanceState?.getBoolean(STATE_AWAITING_TAB) == true) {
            finishAndRemoveTask()
            return
        }

        if (savedInstanceState != null) {
            cameraId = savedInstanceState.getString(STATE_CAMERA)
            showSettings = savedInstanceState.getBoolean(STATE_SETTINGS)
            webUrl = savedInstanceState.getString(STATE_WEB_URL)
            lastCode = savedInstanceState.getString(STATE_LAST_CODE)
        } else {
            openFromIntent(intent)
        }

        setContent {
            SnapStashTheme {
                val button = ButtonStore.get(cameraId)
                when {
                    showSettings -> SettingsScreen(onBack = { showSettings = false })
                    button != null && button.isScan -> webUrl.let { url ->
                        if (url != null) {
                            WebPageScreen(
                                url = url,
                                buttonLabel = button.label,
                                onBack = { webUrl = null },
                                onDone = ::closeAndForget,
                            )
                        } else {
                            ScanScreen(
                                button = button,
                                ignoreUntilGone = lastCode,
                                onBack = { cameraId = null; lastCode = null },
                                onLink = { link, code -> lastCode = code; openPage(link) },
                            )
                        }
                    }
                    button != null -> CameraScreen(
                        button = button,
                        onBack = { cameraId = null },
                        // One-shot photo saved: close SnapStash, back to wherever the user came from.
                        onDone = { finish() },
                    )
                    else -> HomeScreen(
                        buttons = ButtonStore.buttons,
                        onOpen = { cameraId = it.id },
                        onBrowse = { browse(it) },
                        onSettings = { showSettings = true },
                    )
                }
            }
        }
    }

    // A shortcut tapped while the app is already open switches straight to that camera.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Opened on purpose (a shortcut, SnapStash Quick) while a tab was up: stay open.
        awaitingTab = false
        openFromIntent(intent)
    }

    private fun openFromIntent(intent: Intent?) {
        val id = intent?.getStringExtra(Shortcuts.EXTRA_BUTTON_ID) ?: return
        if (ButtonStore.get(id) != null) {
            showSettings = false
            webUrl = null
            lastCode = null
            cameraId = id
        } else {
            Toast.makeText(this, "That button no longer exists", Toast.LENGTH_SHORT).show()
        }
    }

    /** Shows the folder's photos in the phone's file manager. */
    private fun browse(button: CaptureButton) {
        if (!FolderAccess.openInFiles(this, Uri.parse(button.folderUri))) {
            Toast.makeText(this, "No file manager on this phone can open that folder", Toast.LENGTH_LONG).show()
        }
    }

    /** Opens a scanned link where Settings → Scanned pages says, falling back to SnapStash. */
    private fun openPage(link: String) {
        if (ScanPages.opener(this) == PageOpener.FIREFOX) {
            if (ScanPages.openInFirefox(this, link)) {
                awaitingTab = true
                hiddenByTab = false
                return
            }
            Toast.makeText(this, "Couldn't open Firefox, so the page opens in SnapStash", Toast.LENGTH_LONG).show()
        }
        webUrl = link
    }

    override fun onStop() {
        super.onStop()
        if (awaitingTab) hiddenByTab = true
    }

    // Back here after Firefox's tab: it was closed (its ✕ or Back), so finish the job and close.
    override fun onResume() {
        super.onResume()
        if (awaitingTab && hiddenByTab) {
            awaitingTab = false
            closeAndForget()
        }
    }

    /**
     * Done on a scanned page: close SnapStash and take it off the recent-apps list in one go,
     * so there's nothing left to swipe away.
     */
    private fun closeAndForget() {
        CookieManager.getInstance().flush() // keep the site's login for next time
        finishAndRemoveTask()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_CAMERA, cameraId)
        outState.putBoolean(STATE_SETTINGS, showSettings)
        outState.putString(STATE_WEB_URL, webUrl)
        outState.putString(STATE_LAST_CODE, lastCode)
        outState.putBoolean(STATE_AWAITING_TAB, awaitingTab)
    }

    private companion object {
        const val STATE_CAMERA = "camera"
        const val STATE_SETTINGS = "settings"
        const val STATE_WEB_URL = "web_url"
        const val STATE_LAST_CODE = "last_code"
        const val STATE_AWAITING_TAB = "awaiting_tab"
    }
}

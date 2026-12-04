package io.github.murrayb52.snapstash

import androidx.compose.ui.graphics.Color
import java.util.UUID

/**
 * A user-defined button. A [Kind.PHOTO] button has a folder its photos go into; the folder is
 * fixed per button, so where a photo lands is decided by which button was pressed, never
 * afterwards. A [Kind.SCAN] button scans a QR code or barcode and opens its link in the app.
 *
 * Nothing is predefined: buttons are created in Settings.
 */
data class CaptureButton(
    /** Stable id; shortcuts on the home screen refer to it, so it never changes. */
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    /** Storage Access Framework tree URI of the chosen folder. Empty for a scan button. */
    val folderUri: String,
    val colorIndex: Int = 0,
    /** Optional picture for the folder, a file name in [FolderIcons]' storage. */
    val iconFile: String? = null,
    val kind: Kind = Kind.PHOTO,
    /**
     * Scan buttons only: the site this button's codes go to, learnt from the first code scanned.
     * A later code that goes anywhere else gets a warning before it opens (see [ScanLinks]).
     */
    val trustedHost: String? = null,
) {
    enum class Kind { PHOTO, SCAN }

    val isScan: Boolean get() = kind == Kind.SCAN

    val color: Color get() = Color(PALETTE[Math.floorMod(colorIndex, PALETTE.size)])

    /** Filename prefix derived from the label, e.g. "Clicks receipts" -> "clicks_receipts". */
    val filePrefix: String get() = slug(label)

    companion object {
        val PALETTE = longArrayOf(
            // Folder colours. Light enough for dark ink text, like real coloured file folders.
            0xFFE9C46A, // manila
            0xFF8EB8E5, // sky
            0xFF8FC79F, // sage
            0xFFF2998E, // coral
            0xFFBBA8E3, // lavender
            0xFF6CC8C2, // teal
        )

        fun slug(label: String): String =
            label.trim().lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .ifEmpty { "photo" }
    }
}

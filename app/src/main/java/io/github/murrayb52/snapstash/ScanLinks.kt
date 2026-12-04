package io.github.murrayb52.snapstash

/**
 * What to do with a scanned code. Pure Kotlin (no android.net.Uri) so it's unit-tested on the JVM.
 *
 * A scan button learns the site its codes go to from the first one it opens. After that, a code
 * for any other site is held back with a warning, because a fake QR sticker on a parking meter
 * looks exactly like the real one.
 */
object ScanLinks {

    sealed interface Verdict {
        /** A link to the button's usual site, or the first link the button has seen. */
        data class Open(val url: String, val host: String) : Verdict

        /** A link to a different site from the one this button's codes usually go to. */
        data class Unfamiliar(val url: String, val host: String, val usualHost: String) : Verdict

        /** Not a web link: plain text, a product barcode, a Wi-Fi code and so on. */
        data class NotALink(val text: String) : Verdict
    }

    fun check(raw: String, trustedHost: String?): Verdict {
        val url = toUrl(raw) ?: return Verdict.NotALink(raw.trim())
        val host = hostOf(url) ?: return Verdict.NotALink(raw.trim())
        return if (trustedHost == null || host == trustedHost) Verdict.Open(url, host)
        else Verdict.Unfamiliar(url, host, trustedHost)
    }

    /** An http(s) URL for the code, adding https:// to a bare "example.com/pay" style code. */
    fun toUrl(raw: String): String? {
        val text = raw.trim()
        if (text.isEmpty() || text.any { it.isWhitespace() }) return null
        if (SCHEME.containsMatchIn(text)) return text
        if (text.contains("://")) return null // another scheme, e.g. ftp:// or an app link
        return if (BARE_DOMAIN.matches(text)) "https://$text" else null
    }

    /**
     * The site part of a URL, lower case and without "www.", e.g. "parkit.co.za". Anything before
     * an "@" is a user name, not the site: "https://parkit.co.za@evil.example" goes to evil.example.
     */
    fun hostOf(url: String): String? {
        val match = HOST.find(url) ?: return null
        return match.groupValues[1].lowercase().removePrefix("www.").trimEnd('.').ifEmpty { null }
    }

    private val SCHEME = Regex("^https?://", RegexOption.IGNORE_CASE)
    private val HOST = Regex("^https?://(?:[^@/?#]*@)?([^/:?#@]+)", RegexOption.IGNORE_CASE)
    private val BARE_DOMAIN = Regex("^(?:[a-z0-9-]+\\.)+[a-z]{2,}(?:[/?#].*)?$", RegexOption.IGNORE_CASE)
}

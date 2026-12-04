package io.github.murrayb52.snapstash

import io.github.murrayb52.snapstash.ScanLinks.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScanLinksTest {
    @Test
    fun firstLinkOpensAndNamesItsSite() {
        assertEquals(
            Verdict.Open("https://www.parkit.co.za/pay?bay=12", "parkit.co.za"),
            ScanLinks.check("  https://www.parkit.co.za/pay?bay=12 ", trustedHost = null),
        )
    }

    @Test
    fun linkToTheUsualSiteOpens() {
        assertEquals(
            Verdict.Open("https://parkit.co.za/z/88", "parkit.co.za"),
            ScanLinks.check("https://parkit.co.za/z/88", trustedHost = "parkit.co.za"),
        )
    }

    @Test
    fun linkToAnotherSiteIsHeldBack() {
        assertEquals(
            Verdict.Unfamiliar("https://parklt.co.za/pay", "parklt.co.za", "parkit.co.za"),
            ScanLinks.check("https://parklt.co.za/pay", trustedHost = "parkit.co.za"),
        )
    }

    @Test
    fun aUserNameDisguisingTheSiteIsSeenThrough() {
        assertEquals("evil.example", ScanLinks.hostOf("https://parkit.co.za@evil.example/pay"))
        assertEquals("evil.example", ScanLinks.hostOf("https://parkit.co.za:pw@evil.example:8443/"))
    }

    @Test
    fun hostIsLowerCaseWithoutWwwOrPort() {
        assertEquals("parkit.co.za", ScanLinks.hostOf("HTTPS://WWW.ParkIt.co.za:443/x"))
        assertEquals("pay.parkit.co.za", ScanLinks.hostOf("http://pay.parkit.co.za?x=1"))
    }

    @Test
    fun bareDomainsGetHttps() {
        assertEquals("https://parkit.co.za/pay/12", ScanLinks.toUrl("parkit.co.za/pay/12"))
        assertEquals("https://example.com", ScanLinks.toUrl("example.com"))
    }

    @Test
    fun otherCodesAreNotLinks() {
        assertEquals(Verdict.NotALink("6001234567890"), ScanLinks.check("6001234567890", null))
        assertEquals(Verdict.NotALink("hello world"), ScanLinks.check("hello world", null))
        assertNull(ScanLinks.toUrl("WIFI:S:Home;T:WPA;P:secret;;"))
        assertNull(ScanLinks.toUrl("javascript:alert(1)"))
        assertNull(ScanLinks.toUrl("ftp://example.com/file"))
        assertNull(ScanLinks.toUrl("intent://pay#Intent;scheme=bank;end"))
        assertNull(ScanLinks.toUrl(""))
    }
}

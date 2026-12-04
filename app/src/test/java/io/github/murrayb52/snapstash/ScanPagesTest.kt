package io.github.murrayb52.snapstash

import androidx.activity.ComponentActivity
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ScanPagesTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun firefoxIsTheDefaultAndTheChoiceIsKept() {
        assertEquals(PageOpener.FIREFOX, ScanPages.opener(context))
        ScanPages.setOpener(context, PageOpener.IN_APP)
        assertEquals(PageOpener.IN_APP, ScanPages.opener(context))
    }

    @Test
    fun withoutFirefoxNothingOpensSoThePageFallsBackToSnapStash() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        assertNull(ScanPages.firefoxPackage(activity))
        assertFalse(ScanPages.openInFirefox(activity, "https://parkit.co.za/pay"))
    }
}

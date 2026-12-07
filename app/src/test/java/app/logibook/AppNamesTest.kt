package app.logibook

import app.logibook.ui.common.AppNames
import org.junit.Assert.assertEquals
import org.junit.Test

class AppNamesTest {
    @Test
    fun readableNamesFromPackages() {
        assertEquals("Linkedin", AppNames.fromPackage("com.linkedin.android"))
        assertEquals("Youtube", AppNames.fromPackage("com.google.android.youtube"))
        assertEquals("Whatsapp", AppNames.fromPackage("com.whatsapp"))
        assertEquals("Amazon", AppNames.fromPackage("in.amazon.mShop.android.shopping"))
    }
}

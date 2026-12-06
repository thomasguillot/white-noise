package io.github.thomasguillot.whitenoise

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LoopsBundledTest {
    @Test
    fun everyLoopIsABundledRawResource() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        for (name in listOf("brown", "pink", "white", "fan")) {
            val id = context.resources.getIdentifier(name, "raw", context.packageName)
            assertNotEquals("raw/$name is missing", 0, id)
        }
    }
}

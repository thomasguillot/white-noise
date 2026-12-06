package io.github.thomasguillot.whitenoise

import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MetadataTest {
    private val fastlane = File("../../fastlane/metadata/android/en-US")

    private fun text(path: String) = File(fastlane, path).readText()

    @Test
    fun titleIsTheAppName() {
        assertEquals("White Noise", text("title.txt").trim())
    }

    @Test
    fun shortDescriptionFitsTheStoreLimit() {
        val short = text("short_description.txt").trim()
        assertTrue(short.isNotEmpty())
        assertTrue("short description is ${short.length} characters", short.length <= 80)
    }

    @Test
    fun fullDescriptionCoversTheApp() {
        val full = text("full_description.txt")
        for (word in listOf("Brown", "Pink", "White", "Fan", "System", "Light", "Dark", "12 h", "MIT")) {
            assertTrue("full description is missing $word", full.contains(word))
        }
        assertFalse("no em dashes", full.contains('—'))
    }

    @Test
    fun firstReleaseHasAChangelog() {
        assertEquals("First release.", text("changelogs/1.txt").trim())
    }

    @Test
    fun storeIconIsTheBrandingIcon() {
        val store = File(fastlane, "images/icon.png").readBytes()
        val branding = File("../../branding/icon-512.png").readBytes()
        assertTrue(store.contentEquals(branding))
    }

    @Test
    fun launcherIconHasAdaptiveAndThemedLayers() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        for ((type, name) in listOf(
            "mipmap" to "ic_launcher",
            "mipmap" to "ic_launcher_round",
            "drawable" to "ic_launcher_background",
            "drawable" to "ic_launcher_foreground",
            "drawable" to "ic_launcher_monochrome",
            "drawable" to "ic_notification",
        )) {
            assertNotEquals("$type/$name is missing", 0, context.resources.getIdentifier(name, type, context.packageName))
        }
    }

    @Test
    fun mergedManifestHasNoNetworkPermissions() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val requested = info.requestedPermissions.orEmpty().toList()
        assertTrue("expected the playback permissions to be merged: $requested", "android.permission.FOREGROUND_SERVICE" in requested)
        assertFalse(requested.toString(), "android.permission.INTERNET" in requested)
        assertFalse(requested.toString(), "android.permission.ACCESS_NETWORK_STATE" in requested)
    }
}

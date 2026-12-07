package com.whitenoise.app

import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MetadataTest {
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

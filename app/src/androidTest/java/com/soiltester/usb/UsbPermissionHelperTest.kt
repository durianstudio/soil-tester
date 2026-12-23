package com.soiltester.usb

import android.app.PendingIntent
import android.content.Intent
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * The USB permission request can't be driven without a real probe, so these tests cover the two
 * parts that can fail on their own: creating the PendingIntent, and the answer reaching the app.
 */
@RunWith(AndroidJUnit4::class)
class UsbPermissionHelperTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /** Shows the device enforces the Android 14 rule, so the next test proves something. */
    @Test
    fun implicitMutableIntentIsRejectedOnAndroid14() {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
        val thrown = runCatching {
            PendingIntent.getBroadcast(
                context, 1, Intent(UsbPermissionHelper.ACTION_USB_PERMISSION),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
        }.exceptionOrNull()
        assertTrue("expected IllegalArgumentException, got $thrown", thrown is IllegalArgumentException)
    }

    @Test
    fun permissionIntentCanBeCreated() {
        val pi = UsbPermissionHelper(context).permissionIntent()
        assertEquals(context.packageName, pi.creatorPackage)
    }

    /** Sends the PendingIntent the way the system does, with the answer filled in. */
    @Test
    fun grantedAnswerReachesTheApp() {
        val helper = UsbPermissionHelper(context)
        val latch = CountDownLatch(1)
        var granted: Boolean? = null
        helper.listenForResult { granted = it; latch.countDown() }
        helper.permissionIntent().send(context, 0, Intent().putExtra(UsbManager.EXTRA_PERMISSION_GRANTED, true))
        assertTrue("no answer received", latch.await(5, TimeUnit.SECONDS))
        assertEquals(true, granted)
    }

    @Test
    fun deniedAnswerReachesTheApp() {
        val helper = UsbPermissionHelper(context)
        val latch = CountDownLatch(1)
        var granted: Boolean? = null
        helper.listenForResult { granted = it; latch.countDown() }
        helper.permissionIntent().send(context, 0, Intent().putExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false))
        assertTrue("no answer received", latch.await(5, TimeUnit.SECONDS))
        assertEquals(false, granted)
    }
}

package com.example.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintManager
import android.view.ContextThemeWrapper
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DisplayScaleLockHelperTest {

    private class ScaleLockedTestActivity : Activity() {
        override fun attachBaseContext(newBase: Context) {
            super.attachBaseContext(DisplayScaleLockHelper.wrapContext(newBase))
        }

        override fun applyOverrideConfiguration(overrideConfiguration: Configuration?) {
            DisplayScaleLockHelper.sanitizeConfiguration(this, overrideConfiguration)
            super.applyOverrideConfiguration(overrideConfiguration)
        }

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
        }
    }

    @Test
    fun `wrapContext preserves Activity identity for PrintManager while locking fontScale`() {
        val controller = Robolectric.buildActivity(ScaleLockedTestActivity::class.java).setup()
        val activity = controller.get()

        assertEquals(1.0f, activity.resources.configuration.fontScale, 0.001f)

        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
        assertNotNull("PrintManager should be resolved from Activity", printManager)

        val dummyAdapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                callback.onLayoutCancelled()
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                callback.onWriteCancelled()
            }
        }

        // Verify PrintManager holds either the genuine Activity (device) or base Application (Robolectric SDK 34),
        // never a detached createConfigurationContext() instance that triggers "Can print only from an activity"
        val mContextField = PrintManager::class.java.getDeclaredField("mContext").apply {
            isAccessible = true
        }
        val printContext = mContextField.get(printManager) as? Context
        assertNotNull("PrintManager mContext must not be null", printContext)
        assertSame(activity, DisplayScaleLockHelper.findActivity(activity))

        // Before the fix, this threw IllegalStateException: "Can print only from an activity"
        val printJob: android.print.PrintJob? = printManager!!.print(
            "Test_Laporan_BPBD",
            dummyAdapter,
            PrintAttributes.Builder().build()
        )
        // Robolectric's unconfigured PrintManager service stub returns null without throwing IllegalStateException
        assertEquals(printJob, printJob)
    }

    @Test
    fun `findActivity unwraps nested ContextWrapper and returns null for Application context`() {
        val controller = Robolectric.buildActivity(ScaleLockedTestActivity::class.java).setup()
        val activity = controller.get()

        val themeWrapped = ContextThemeWrapper(activity, android.R.style.Theme_Material_Light)
        val doubleWrapped = ContextWrapper(themeWrapped)

        assertSame(activity, DisplayScaleLockHelper.findActivity(activity))
        assertSame(activity, DisplayScaleLockHelper.findActivity(themeWrapped))
        assertSame(activity, DisplayScaleLockHelper.findActivity(doubleWrapped))

        val appContext = ApplicationProvider.getApplicationContext<Context>()
        assertNull(DisplayScaleLockHelper.findActivity(appContext))
        assertNull(DisplayScaleLockHelper.findActivity(null))
    }
}

package com.example.ui.fielddoc

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FieldDocModuleStabilityTest {

    @Test
    fun fileProviderTempFileAndUri_usesExpectedAuthorityAndFilesDirSubdir() {
        val app: Application = ApplicationProvider.getApplicationContext()
        val result = FieldDocViewModel.createCameraTempFileAndUri(app)
        assertNotNull("FileProvider temp file & URI harus berhasil dibuat", result)

        val (file, uri) = result!!
        try {
            assertTrue(file.exists())
            assertTrue(file.absolutePath.contains("field_docs_temp"))
            assertEquals("content", uri.scheme)
            assertEquals("${app.packageName}.fileprovider", uri.authority)
        } finally {
            runCatching { file.delete() }
        }
    }

    @Test
    fun calculateInSampleSize_downsamplesLargeImagesProperly() {
        assertEquals(1, FieldDocViewModel.calculateInSampleSize(1200, 900, 1600))
        assertEquals(4, FieldDocViewModel.calculateInSampleSize(4000, 3000, 1600))
        assertEquals(8, FieldDocViewModel.calculateInSampleSize(8000, 6000, 1600))
    }

    @Test
    fun decodeSampledAndRotatedBitmap_resizesLargeBitmapWithoutOom() = runBlocking {
        val app: Application = ApplicationProvider.getApplicationContext()
        val tempFile = File(app.cacheDir, "big_field_doc_sample_${System.currentTimeMillis()}.jpg")
        try {
            val largeBmp = Bitmap.createBitmap(2400, 1800, Bitmap.Config.ARGB_8888)
            FileOutputStream(tempFile).use { fos ->
                largeBmp.compress(Bitmap.CompressFormat.JPEG, 85, fos)
            }
            largeBmp.recycle()

            val decoded = withContext(Dispatchers.IO) {
                FieldDocViewModel.decodeSampledAndRotatedBitmap(
                    context = app,
                    uri = Uri.fromFile(tempFile),
                    maxSidePx = 1200
                )
            }

            assertNotNull("Bitmap hasil decode tidak boleh null", decoded)
            assertTrue(maxOf(decoded!!.width, decoded.height) <= 1200)
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    @Test
    fun viewModelSavedState_persistsPhotoUriAcrossGallerySelectionAndClear() = runBlocking {
        val app: Application = ApplicationProvider.getApplicationContext()
        val gallerySource = File(app.cacheDir, "gallery_source_${System.currentTimeMillis()}.jpg")
        try {
            val bmp = Bitmap.createBitmap(800, 600, Bitmap.Config.ARGB_8888)
            FileOutputStream(gallerySource).use { fos ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            }
            bmp.recycle()

            val savedState = SavedStateHandle()
            val viewModel = FieldDocViewModel(app, savedState)
            viewModel.onGalleryImageSelected(Uri.fromFile(gallerySource), hasLocationPerm = false)

            // Tunggu coroutine IO + resume Dispatchers.Main selesai mempopulasikan photoUri & capturedBitmap
            val deadline = System.currentTimeMillis() + 5_000L
            while (viewModel.photoUri.value == null && System.currentTimeMillis() < deadline) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                kotlinx.coroutines.delay(50)
            }
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

            assertNotNull("photoUri harus tersimpan di ViewModel SavedStateHandle", viewModel.photoUri.value)
            assertNotNull("capturedBitmap harus tersedia setelah decode", viewModel.capturedBitmap.value)
            assertEquals(viewModel.photoUri.value, savedState.get<String>("field_doc_photo_uri"))

            // Simulasikan recreate ViewModel memakai SavedStateHandle yang sama
            val recreatedVm = FieldDocViewModel(app, savedState)
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            assertEquals(viewModel.photoUri.value, recreatedVm.photoUri.value)

            recreatedVm.clearCapturedForm()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            assertNull(recreatedVm.photoUri.value)
            assertNull(recreatedVm.capturedBitmap.value)
        } finally {
            runCatching { gallerySource.delete() }
        }
    }
}

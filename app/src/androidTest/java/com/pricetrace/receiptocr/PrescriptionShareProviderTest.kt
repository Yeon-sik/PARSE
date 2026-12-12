package com.pricetrace.receiptocr

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.pricetrace.receiptocr.information.PrescriptionShareCache
import java.io.File
import java.io.FileNotFoundException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test

class PrescriptionShareProviderTest {
    @Test fun delayedReadThenExpiryAndFailedDelivery() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val resolver = context.contentResolver
        val cache = PrescriptionShareCache(context.cacheDir)
        lateinit var file: File
        try {
            cache.dispatch(false, { it.write(42) }) { file = it; throw ActivityNotFoundException() }
            fail("Missing receiver must fail")
        } catch (_: ActivityNotFoundException) {
            assertFalse(file.exists())
        }
        val source = File.createTempFile("synthetic-source", ".json", context.cacheDir)
        source.writeText("42")
        fun sha() = java.security.MessageDigest.getInstance("SHA-256").digest(source.readBytes())
        val before = sha()
        try {
            cache.dispatch(false, { it.write(source.readBytes()) }) { file = it }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            val intent = prescriptionShareIntent(uri, "application/json")
            assertEquals(Intent.ACTION_SEND, intent.action)
            assertEquals("com.yeonsik.health.health_observation_app", intent.`package`)
            assertEquals(Intent.FLAG_GRANT_READ_URI_PERMISSION, intent.flags)
            assertEquals(uri, intent.clipData!!.getItemAt(0).uri)
            assertEquals(uri, intent.extras!!.get(Intent.EXTRA_STREAM))
            delay(100)
            assertArrayEquals(source.readBytes(), resolver.openInputStream(uri)!!.use { it.readBytes() })
            assertThrows(FileNotFoundException::class.java) {
                resolver.openFileDescriptor(uri, "rw")?.close()
            }
            assertTrue(file.setLastModified(System.currentTimeMillis() - PrescriptionShareCache.LIFETIME_MS - 5000))
            assertThrows(FileNotFoundException::class.java) { resolver.openInputStream(uri)?.close() }
            PrescriptionShareCache(context.cacheDir).resumeCleanup()
            withTimeout(5000L) { while (file.exists()) delay(50) }
            assertArrayEquals(before, sha())
        } finally {
            source.delete()
            file.delete()
        }
    }
}

package com.pricetrace.receiptocr.information

import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PrescriptionShareCacheTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun bothLimitsAreInclusiveAndFailedWritesLeaveNoCopy() {
        val cache = PrescriptionShareCache(temp.root)
        val data = ByteArray(8192)
        for ((photo, size) in listOf(false to 1, true to 25)) {
            val max = size * 1024 * 1024
            val file = cache.prepare(photo) { out -> repeat(max / data.size) { out.write(data) } }
            assertEquals(max.toLong(), file.length())
            assertTrue(file.delete())
            assertThrows(IllegalArgumentException::class.java) {
                cache.prepare(photo) { out ->
                    repeat(max / data.size) { out.write(data) }
                    out.write(1)
                }
            }
            assertTrue(file.parentFile!!.listFiles()!!.isEmpty())
        }
    }

    @Test fun failedHandoffOrCancellationKeepsOnlyTheOriginal() = runBlocking {
        val original = temp.newFile().apply { writeText("source") }
        val cache = PrescriptionShareCache(temp.root)
        for (failure in listOf(IllegalStateException("no receiver"), CancellationException())) {
            var copy: File? = null
            val result = runCatching {
                cache.dispatch(false, { it.write(original.readBytes()) }) { copy = it; throw failure }
            }
            assertSame(failure, result.exceptionOrNull())
            assertFalse(checkNotNull(copy).exists())
            assertEquals("source", original.readText())
        }
    }

    @Test fun cleanupAfterSuccessfulShareKeepsOriginalDigest() = runBlocking {
        val original = temp.newFile().apply { writeText("""{"fixture":"private"}""") }
        fun digest(file: File) = java.security.MessageDigest.getInstance("SHA-256").digest(file.readBytes())
        val before = digest(original)
        val start = System.currentTimeMillis()
        val cache = PrescriptionShareCache(temp.root) { start }
        lateinit var copy: File
        cache.dispatch(false, { it.write(original.readBytes()) }) { copy = it }
        assertArrayEquals(before, digest(copy))
        val restart = PrescriptionShareCache(temp.root) { start + PrescriptionShareCache.LIFETIME_MS }
        restart.resumeCleanup()
        kotlinx.coroutines.withTimeout(5_000L) {
            while (copy.exists()) kotlinx.coroutines.delay(25L)
        }
        assertArrayEquals(before, digest(original))
    }

    @Test fun twoSharesDoNotOverwriteAndRestartDoesNotExtendTheLease() = runBlocking {
        var now = System.currentTimeMillis()
        val cache = PrescriptionShareCache(temp.root) { now }
        val copies = mutableListOf<File>()
        repeat(2) { i -> cache.dispatch(false, { it.write(i) }) { copies.add(it) } }
        assertNotEquals(copies[0], copies[1])
        now += PrescriptionShareCache.LIFETIME_MS - 1
        val restarted = PrescriptionShareCache(temp.root) { now }
        for ((i, copy) in copies.withIndex()) {
            assertEquals(1L, restarted.remainingMillis(copy))
            assertEquals(i, copy.readBytes().single().toInt())
        }
        now++
        assertEquals(0L, restarted.remainingMillis(copies.first()))
    }
}

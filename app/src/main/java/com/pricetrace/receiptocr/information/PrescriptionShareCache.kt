package com.pricetrace.receiptocr.information

import java.io.File
import java.io.OutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Only owns temporary copies. The source archive is outside this directory. */
internal class PrescriptionShareCache(
    cacheDir: File,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val directory = File(cacheDir, "health-prescription-share")

    suspend fun dispatch(photo: Boolean, export: (OutputStream) -> Unit, launch: (File) -> Unit) {
        // Track the copy before returning to the caller's dispatcher: cancellation
        // can arrive between completion of the write and resuming on the UI thread.
        var pending: File? = null
        try {
            withContext(Dispatchers.IO) { pending = prepare(photo, export) }
            val file = checkNotNull(pending)
            launch(file)
            scheduleRemoval(file)
            pending = null
        } finally {
            pending?.let { file -> withContext(NonCancellable + Dispatchers.IO) { file.delete() } }
        }
    }

    fun prepare(photo: Boolean, export: (OutputStream) -> Unit): File {
        check(directory.isDirectory || directory.mkdirs() || directory.isDirectory)
        val target = File.createTempFile("share-", if (photo) ".image" else ".json", directory)
        try {
            val limit = if (photo) MAX_PHOTO_BYTES else MAX_JSON_BYTES
            target.outputStream().use { sink ->
                // Stop oversized exports before filling the cache with a complete source.
                export(object : OutputStream() {
                    private var remaining = limit
                    override fun write(b: Int) {
                        require(remaining > 0)
                        sink.write(b)
                        remaining--
                    }
                    override fun write(b: ByteArray, off: Int, len: Int) {
                        require(len <= remaining)
                        sink.write(b, off, len)
                        remaining -= len
                    }
                })
            }
            require(target.length() > 0)
            check(target.setLastModified(now()))
            return target
        } catch (failure: Throwable) {
            target.delete()
            throw failure
        }
    }

    fun remainingMillis(file: File): Long {
        val age = now() - file.lastModified()
        return if (age in 0 until LIFETIME_MS) LIFETIME_MS - age else 0
    }

    // Android can stop the process during the lease. Resume cleanup on next startup.
    fun resumeCleanup() {
        scope.launch {
            directory.listFiles()?.filter(File::isFile)?.forEach(::scheduleRemoval)
        }
    }

    private fun scheduleRemoval(file: File) {
        scope.launch {
            delay(remainingMillis(file))
            file.delete()
        }
    }

    companion object {
        const val MAX_JSON_BYTES = 1024 * 1024
        const val MAX_PHOTO_BYTES = 25 * MAX_JSON_BYTES
        const val LIFETIME_MS = 15 * 60 * 1000L
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}

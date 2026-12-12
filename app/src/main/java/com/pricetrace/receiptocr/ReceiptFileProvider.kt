package com.pricetrace.receiptocr

import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.core.content.FileProvider
import com.pricetrace.receiptocr.information.PrescriptionShareCache
import java.io.File
import java.io.FileNotFoundException

/** Refuse stale grants even if cleanup was delayed while the app was stopped. */
class ReceiptFileProvider : FileProvider() {
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        if (uri.pathSegments.firstOrNull() == "health_prescription_share") {
            val cacheDir = requireNotNull(context).cacheDir
            val file = File(cacheDir, "health-prescription-share/${uri.lastPathSegment}")
            if (mode != "r" || !file.isFile || PrescriptionShareCache(cacheDir).remainingMillis(file) == 0L) {
                throw FileNotFoundException("Prescription copy unavailable")
            }
        }
        return super.openFile(uri, mode)
    }
}

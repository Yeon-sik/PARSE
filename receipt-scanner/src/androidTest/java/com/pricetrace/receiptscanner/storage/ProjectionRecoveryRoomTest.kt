package com.pricetrace.receiptscanner.storage

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pricetrace.receiptscanner.recovery.Interruption
import com.pricetrace.receiptscanner.recovery.PURCHASE_FIXTURE
import com.pricetrace.receiptscanner.recovery.SESSION_ID
import com.pricetrace.receiptscanner.recovery.verifyProjectionRecovery
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ProjectionRecoveryRoomTest {
    @Test fun lostResponseKeepsPaymentAndGatesNutrition() = exercise(Interruption.RESPONSE_LOST)
    @Test fun acceptedBeforeLocalCommitReusesKeyAfterReopen() = exercise(Interruption.BEFORE_LOCAL_COMMIT)
    @Test fun receiverOwnerRejectionRequiresReview() = exercise(Interruption.OWNER_REJECTED)

    private fun exercise(interruption: Interruption) = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val json = instrumentation.context.assets.open(PURCHASE_FIXTURE).bufferedReader().use { it.readText() }
        val source = "recovery-${UUID.randomUUID()}.db"
        val copy = "copy-$source"
        val snapshot = context.cacheDir.resolve("$source.json")
        var database: ReceiptDatabase? = null
        fun open(name: String): RoomIngestionSessionStore {
            database?.close()
            val next = Room.databaseBuilder(context, ReceiptDatabase::class.java, name)
                .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
                .allowMainThreadQueries()
                .build()
            database = next
            return RoomIngestionSessionStore(next.receiptSessionDao())
        }
        try {
            val expected = verifyProjectionRecovery(json, interruption, snapshot) { open(source) }
            database?.close()
            database = null
            // Simulate an offline restore to a new filename without replacing the source DB.
            val original = context.getDatabasePath(source)
            val before = original.readBytes()
            val destination = context.getDatabasePath(copy)
            original.copyTo(destination)
            assertArrayEquals(before, destination.readBytes())
            val restored = open(copy)
            assertEquals(expected, restored.get(SESSION_ID))
            val sql = requireNotNull(database).openHelper.readableDatabase
            assertEquals(14, sql.version)
            for ((table, count) in mapOf(
                "ingestion_sessions" to 1,
                "ingestion_projections" to expected.projections.size,
                "ingestion_attachments" to expected.attachments.size,
            )) {
                sql.query("SELECT count(*) FROM $table").use {
                    check(it.moveToFirst())
                    assertEquals(count, it.getInt(0))
                }
            }
            assertArrayEquals(before, original.readBytes())
        } finally {
            database?.close()
            snapshot.delete()
            context.deleteDatabase(source)
            context.deleteDatabase(copy)
        }
    }
}

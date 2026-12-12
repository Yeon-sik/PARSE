package com.pricetrace.receiptocr.information

import com.pricetrace.receiptscanner.information.InformationRecordCodec
import java.io.File
import java.util.UUID
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Test-only literal baseline. No persistent index or changes to archive ownership. */
class ArchiveSearchBaselineTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun lookupFromFreshLocalSnapshots() {
        val a = temporary.newFolder("a")
        val b = temporary.newFolder("b")
        val archive = AndroidInformationStore(a)
        val vector = Json.parseToJsonElement(File("../contracts/information-record.v1.cases.json").readText())
            .jsonObject.getValue("accepted").jsonArray.first().jsonObject.getValue("record").jsonObject
        fun save(title: String): String {
            val id = UUID.randomUUID().toString()
            val record = JsonObject(vector + mapOf("title" to JsonPrimitive(title), "record_id" to JsonPrimitive(id)))
            archive.save(InformationRecordCodec.decode(record.toString()))
            return id
        }
        repeat(99) { save("합성 기록 $it") }
        val target = save("가온식당 2026-07-12 23800원")
        fun results(root: File, text: String): List<String> = AndroidInformationStore(root).snapshot().records
            .filter { it.record.title.contains(text, ignoreCase = true) }.take(5).map { it.record.id }
        val queries = listOf("가온식당", "2026-07-12", "23800", "가온식땅")
        val snapshot = archive.snapshot()
        assertEquals(100, snapshot.records.size)
        val hits = queries.mapIndexed { index, query ->
            val start = System.nanoTime()
            val found = target in results(a, query)
            println("literal query=$index hitAt5=$found elapsedMicros=${(System.nanoTime() - start) / 1000}")
            found
        }
        assertEquals(listOf(true, true, true, false), hits)
        assertTrue(results(b, queries.first()).isEmpty())
        // Simulate disappearance only in this disposable test store.
        assertTrue(File(a, "records/$target.json").delete())
        assertTrue(results(a, queries.first()).isEmpty())
    }
}

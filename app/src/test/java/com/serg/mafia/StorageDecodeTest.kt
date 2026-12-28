package com.serg.mafia

import com.serg.mafia.data.PrefsMafiaStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Розбір збереженої історії: биті партії не губляться мовчки, а рахуються. */
class StorageDecodeTest {

    private val good = """{"id":"g1","timestampMs":1,"winner":"RED","players":[{"seat":1,"name":"A","role":"CIVILIAN"}],"log":[]}"""

    @Test
    fun `цілі партії читаються, биті рахуються як пропущені`() {
        val raw = """[$good, {"id":"bad","players":[{"seat":1,"name":"B","role":"NO_SUCH_ROLE"}]}, 42]"""
        val decoded = PrefsMafiaStore.decodeHistoryDetailed(raw)
        assertEquals(listOf("g1"), decoded.records.map { it.id })
        assertEquals(2, decoded.dropped)
    }

    @Test
    fun `зовсім не JSON — виняток, а не тихий порожній список`() {
        var thrown = false
        try {
            PrefsMafiaStore.decodeHistoryDetailed("{не json")
        } catch (e: Exception) {
            thrown = true
        }
        assertTrue(thrown)
    }

    @Test
    fun `decodeHistory лишився сумісним`() {
        assertEquals(1, PrefsMafiaStore.decodeHistory("[$good]").size)
    }
}

package com.serg.mafia

import com.serg.mafia.data.MafiaStore
import com.serg.mafia.model.GameRecord
import com.serg.mafia.model.GameType
import com.serg.mafia.model.GameViewModel
import com.serg.mafia.model.Phase
import com.serg.mafia.model.Role
import com.serg.mafia.model.TimerConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Вибір типу гри: «Класика» / «Не класика» / «Домашня» і його збереження в налаштуваннях. */
class GameTypeTest {

    private class FakeStore(var type: GameType = GameType.DEFAULT) : MafiaStore {
        var saves = 0
        override fun loadRoster(): List<String> = emptyList()
        override fun saveRoster(names: List<String>) {}
        override fun loadHistory(): List<GameRecord> = emptyList()
        override fun saveHistory(records: List<GameRecord>) {}
        override fun loadTimers(): TimerConfig = TimerConfig()
        override fun loadGameType(): GameType = type
        override fun saveGameType(type: GameType) {
            this.type = type
            saves++
        }
    }

    @Test
    fun `за замовчуванням класика ФІІМ на 10 гравців`() {
        val vm = GameViewModel()
        assertEquals(GameType.CLASSIC, vm.gameType)
        assertFalse(vm.s.setup.nonClassic)
        assertEquals(10, vm.s.setup.playerCount)
    }

    @Test
    fun `не класика вмикає некласичний режим, класика — вимикає`() {
        val vm = GameViewModel()
        vm.selectGameType(GameType.NON_CLASSIC)
        assertTrue(vm.s.setup.nonClassic)
        vm.selectGameType(GameType.CLASSIC)
        assertFalse(vm.s.setup.nonClassic)
        assertEquals(mapOf(Role.DON to 1, Role.MAFIA to 2, Role.SHERIFF to 1, Role.CIVILIAN to 6), vm.s.setup.roleCounts)
    }

    @Test
    fun `обраний тип зберігається в налаштуваннях`() {
        val store = FakeStore()
        val vm = GameViewModel(store = store)
        vm.selectGameType(GameType.HOME)
        assertEquals(GameType.HOME, store.type)
        vm.selectGameType(GameType.NON_CLASSIC)
        assertEquals(GameType.NON_CLASSIC, store.type)
        assertEquals(2, store.saves)
    }

    @Test
    fun `збережений тип підхоплюється при старті`() {
        val vm = GameViewModel()
        vm.attachStore(FakeStore(GameType.NON_CLASSIC))
        assertEquals(GameType.NON_CLASSIC, vm.gameType)
        assertTrue(vm.s.setup.nonClassic)

        val fromCtor = GameViewModel(store = FakeStore(GameType.HOME))
        assertEquals(GameType.HOME, fromCtor.gameType)
    }

    @Test
    fun `домашня не змінює склад ФІІМ-партії`() {
        val vm = GameViewModel()
        vm.selectGameType(GameType.NON_CLASSIC)
        vm.selectGameType(GameType.HOME)
        // ФІІМ-налаштування лишаються як були — при поверненні з «Домашньої» нічого не втрачено.
        assertTrue(vm.s.setup.nonClassic)
        vm.selectGameType(GameType.CLASSIC)
        assertFalse(vm.s.setup.nonClassic)
    }

    @Test
    fun `посеред партії тип не ламає поточний склад`() {
        val vm = GameViewModel()
        vm.startDeal()
        assertEquals(Phase.DEAL, vm.s.phase)
        vm.selectGameType(GameType.NON_CLASSIC)
        assertFalse(vm.s.setup.nonClassic)
        assertEquals(GameType.NON_CLASSIC, vm.gameType)
    }

    @Test
    fun `код типу читається назад, невідомий — null`() {
        GameType.entries.forEach { assertEquals(it, GameType.fromCode(it.code)) }
        assertNull(GameType.fromCode("maniac-party"))
        assertNull(GameType.fromCode(null))
    }

    @Test
    fun `домашні правила лишилися — маньяк, 4–20 гравців, ручна кількість чорних, перша ніч у повітря`() {
        val setup = com.serg.mafia.home.Setup(
            playerCount = 6,
            names = com.serg.mafia.home.defaultNames(6),
            withManiac = true,
            mafiaOverride = 2,
            firstNightMiss = true,
        )
        assertTrue(setup.isValid)
        assertEquals(1, setup.roleCounts[com.serg.mafia.home.Role.MANIAC])
        assertEquals(2, setup.mafiaTotal)
        assertFalse(setup.copy(playerCount = 3).isValid)
        assertFalse(setup.copy(playerCount = 21).isValid)
        assertTrue(setup.copy(playerCount = 20, names = com.serg.mafia.home.defaultNames(20)).isValid)
    }

    @Test
    fun `кожна назва типу гри є в словнику`() {
        GameType.entries.forEach { type ->
            com.serg.mafia.ui.Lang.entries.forEach { lang ->
                assertTrue("${lang.code}: ${type.titleKey}", type.titleKey in com.serg.mafia.ui.STRINGS[lang]!!)
            }
        }
    }
}

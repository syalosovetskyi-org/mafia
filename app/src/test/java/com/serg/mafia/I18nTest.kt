package com.serg.mafia

import com.serg.mafia.model.Role
import com.serg.mafia.ui.Lang
import com.serg.mafia.ui.STRINGS
import com.serg.mafia.ui.tr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Перевірка словника: українська — основна, російська та англійська мають кожен ключ. */
class I18nTest {

    @Test
    fun `у кожної ролі є назва і підказка всіма мовами`() {
        Role.entries.forEach { role ->
            Lang.entries.forEach { lang ->
                assertTrue(role.titleKey in STRINGS[lang]!!)
                assertTrue(role.hintKey in STRINGS[lang]!!)
            }
        }
    }

    @Test
    fun `є три мови інтерфейсу — українська, російська, англійська`() {
        assertEquals(listOf(Lang.UK, Lang.RU, Lang.EN), Lang.entries)
        assertEquals(Lang.UK, Lang.of("uk"))
        assertEquals(Lang.RU, Lang.of("ru"))
        assertEquals(Lang.EN, Lang.of("en"))
        assertEquals(Lang.defaultLang(), Lang.of(null))
        assertEquals(Lang.defaultLang(), Lang.of("de"))
    }

    @Test
    fun `у кожної мови є кожен ключ, і зайвих немає`() {
        val uk = STRINGS[Lang.UK]!!.keys
        Lang.entries.forEach { lang ->
            val keys = STRINGS[lang]!!.keys
            assertEquals("${lang.code}: бракує ключів", emptySet<String>(), uk - keys)
            assertEquals("${lang.code}: зайві ключі", emptySet<String>(), keys - uk)
        }
    }

    @Test
    fun `у перекладах стільки ж підстановок, скільки в українському`() {
        val spec = Regex("""%(?:\d+\$)?[-#+ 0,(]*\d*(?:\.\d+)?[sdfx]""")
        val uk = STRINGS[Lang.UK]!!
        val issues = mutableListOf<String>()
        listOf(Lang.RU, Lang.EN).forEach { lang ->
            STRINGS[lang]!!.forEach { (key, value) ->
                val expected = spec.findAll(uk[key] ?: "").map { it.value }.toList()
                val actual = spec.findAll(value).map { it.value }.toList()
                if (expected != actual) issues += "${lang.code}.$key: $expected != $actual"
            }
        }
        assertTrue("Розбіжність підстановок: $issues", issues.isEmpty())
    }

    @Test
    fun `російські рядки без українських літер, англійські без кирилиці`() {
        val ukLetters = Regex("[іїєґІЇЄҐ]")
        val cyrillic = Regex("[а-яА-ЯёЁіїєґІЇЄҐ]")
        val ru = STRINGS[Lang.RU]!!.filterValues { ukLetters.containsMatchIn(it) }
        val en = STRINGS[Lang.EN]!!.filterValues { cyrillic.containsMatchIn(it) }
        assertTrue("RU з українськими літерами: $ru", ru.isEmpty())
        assertTrue("EN з кирилицею: $en", en.isEmpty())
    }

    @Test
    fun `у кожної ролі домашньої гри є назва і підказка всіма мовами`() {
        com.serg.mafia.home.Role.entries.forEach { role ->
            Lang.entries.forEach { lang ->
                assertTrue(role.titleKey in STRINGS[lang]!!)
                assertTrue(role.hintKey in STRINGS[lang]!!)
            }
        }
    }

    @Test
    fun `переклад показується потрібною мовою`() {
        assertEquals("Игрок 3", tr(Lang.RU, "player_n", 3))
        assertEquals("Player 3", tr(Lang.EN, "player_n", 3))
    }

    @Test
    fun `підстановки працюють`() {
        assertEquals("Гравець 3", tr(Lang.UK, "player_n", 3))
    }

    @Test
    fun `невідомий ключ повертає сам ключ`() {
        assertEquals("no_such_key", tr(Lang.UK, "no_such_key"))
    }

    @Test
    fun `перемога міста пишеться з кириличною і`() {
        val text = tr(Lang.UK, "win_red")
        assertEquals("Перемогло місто", text)
        assertTrue(text.contains('\u0456'))
        assertFalse(text.contains('i'))
    }

    @Test
    fun `українські рядки не містять латинську i замість кириличної`() {
        val ukStrings = STRINGS[Lang.UK]!!
        val cyrillicWithLatinI = Regex("([а-яА-ЯёЁіїєґІЇЄҐ]*[iI][а-яА-ЯёЁіїєґІЇЄҐ]+|[а-яА-ЯёЁіїєґІЇЄҐ]+[iI][а-яА-ЯёЁіїєґІЇЄҐ]*)")
        val errors = mutableListOf<String>()
        ukStrings.forEach { (key, value) ->
            if (cyrillicWithLatinI.containsMatchIn(value)) {
                errors += "$key: $value"
            }
        }
        assertTrue("Знайдено українські слова з латинською i: $errors", errors.isEmpty())
    }

    @Test
    fun `усі виклики t та LogEntry відповідають кількості аргументів у словнику`() {
        val srcDir = listOf(
            java.io.File("src/main"),
            java.io.File("app/src/main"),
        ).firstOrNull { it.exists() } ?: return

        val specRegex = Regex("""%(?:\d+\$)?[-#+ 0,(]*\d*(?:\.\d+)?[sdfx]""")
        val uk = STRINGS[Lang.UK]!!

        fun parseCallArgs(txt: String, openParen: Int): List<String> {
            var depth = 1
            var i = openParen + 1
            var inStr = false
            var esc = false
            val args = mutableListOf<String>()
            val cur = StringBuilder()
            while (i < txt.length && depth > 0) {
                val ch = txt[i]
                when {
                    esc -> { cur.append(ch); esc = false }
                    ch == '\\' -> { cur.append(ch); esc = true }
                    ch == '"' -> { inStr = !inStr; cur.append(ch) }
                    inStr -> cur.append(ch)
                    ch in "([{" -> { depth++; cur.append(ch) }
                    ch in ")]}" -> {
                        depth--
                        if (depth == 0) {
                            val s = cur.toString().trim()
                            if (s.isNotEmpty()) args += s
                            break
                        }
                        cur.append(ch)
                    }
                    ch == ',' && depth == 1 -> {
                        args += cur.toString().trim()
                        cur.clear()
                    }
                    else -> cur.append(ch)
                }
                i++
            }
            return args
        }

        val callRegex = Regex("""\b(t|tr|LogEntry)\(""")
        val keyRegex = Regex("""^"([a-z0-9_]+)"$""")
        val issues = mutableListOf<String>()

        srcDir.walkTopDown().filter { it.extension == "kt" }.forEach { file ->
            val txt = file.readText()
            callRegex.findAll(txt).forEach { m ->
                val fn = m.groupValues[1]
                val args = parseCallArgs(txt, m.range.last)
                val keyIdx = if (fn == "tr") 1 else 0
                val keyMatch = args.getOrNull(keyIdx)?.let { keyRegex.matchEntire(it) } ?: return@forEach
                val key = keyMatch.groupValues[1]
                val tmpl = uk[key]
                if (tmpl == null) {
                    issues += "${file.name}: missing key '$key'"
                    return@forEach
                }
                val expected = specRegex.findAll(tmpl).count()
                val rest = args.drop(keyIdx + 1)
                if (rest.firstOrNull()?.startsWith("*") == true) return@forEach
                val argc = if (fn == "LogEntry") {
                    val first = rest.firstOrNull()
                    when {
                        first == null -> 0
                        first.startsWith("listOf(") -> parseCallArgs(first, first.indexOf('(')).size
                        else -> return@forEach
                    }
                } else {
                    rest.size
                }
                if (argc != expected) {
                    issues += "${file.name}: $fn(\"$key\") expected $expected args, got $argc"
                }
            }
        }
        assertTrue("Невідповідності форматних аргументів: $issues", issues.isEmpty())
    }
}

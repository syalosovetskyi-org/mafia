package com.serg.mafia

import com.serg.mafia.crash.CrashReporter
import com.serg.mafia.crash.GlitchTip
import io.sentry.SentryEvent
import io.sentry.protocol.Message
import io.sentry.protocol.SentryException
import io.sentry.protocol.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** Отчёты в GlitchTip: без DSN выключены, наружу не уходят сообщения с именами игроков. */
class GlitchTipTest {

    @Test
    fun `пустой DSN — отчёты выключены, отправка ничего не ломает`() {
        GlitchTip.init(context = android.content.ContextWrapper(null), dsn = "  ")
        assertFalse(GlitchTip.enabled)
        GlitchTip.capture(IllegalStateException("игрок Вася"), "test")
        GlitchTip.breadcrumb("test")
        CrashReporter.report(IllegalStateException("игрок Вася"), "test")
    }

    @Test
    fun `scrub оставляет класс и стек, но не сообщение`() {
        val original = IllegalArgumentException("игрок Вася", RuntimeException("файл /sdcard/x.mp3"))
        val scrubbed = GlitchTip.scrub(original)
        assertEquals(IllegalArgumentException::class.java.name, scrubbed.message)
        assertEquals(RuntimeException::class.java.name, scrubbed.cause!!.message)
        assertFalse(scrubbed.toString().contains("Вася"))
        assertEquals(original.stackTrace.toList(), scrubbed.stackTrace.toList())
    }

    @Test
    fun `необработанное падение уходит без текста исключения и без пользователя`() {
        val event = SentryEvent().apply {
            exceptions = listOf(
                SentryException().apply {
                    type = "IllegalStateException"
                    value = "Гравець Вася отримав 4 фоли"
                },
            )
            message = Message().apply { formatted = "Вася" }
            user = User().apply { username = "Вася" }
        }
        val out = GlitchTip.scrubEvent(event)
        assertNull(out.exceptions!!.single().value)
        assertEquals("IllegalStateException", out.exceptions!!.single().type)
        assertNull(out.message)
        assertNull(out.user)
    }
}

package com.serg.mafia.crash

import android.content.Context
import android.util.Log
import com.serg.mafia.BuildConfig
import io.sentry.Breadcrumb
import io.sentry.Hint
import io.sentry.Sentry
import io.sentry.SentryEvent
import io.sentry.SentryLevel
import io.sentry.SentryOptions
import io.sentry.android.core.SentryAndroid

/**
 * Отчёты об ошибках в свой GlitchTip Сержа (Sentry-совместимый сервер, не облачный sentry.io).
 * Общий для обоих flavor'ов: personal и play.
 *
 * DSN приходит при сборке из env `MAFIA_GLITCHTIP_DSN` в BuildConfig.GLITCHTIP_DSN.
 * Пустой DSN (локальная сборка, форк без секрета) — отчёты выключены, это не ошибка:
 * пишем одно предупреждение в лог и дальше работаем без отправки.
 *
 * Приватность: send_default_pii=false, а в отчёт уходят только класс исключения и стек —
 * сообщения исключений (имена игроков, пути файлов) вычищаются [scrub] и [scrubEvent].
 */
object GlitchTip {
    private const val TAG = "GlitchTip"

    @Volatile
    var enabled: Boolean = false
        private set

    fun init(context: Context, dsn: String = BuildConfig.GLITCHTIP_DSN) {
        if (dsn.isBlank()) {
            Log.w(TAG, "MAFIA_GLITCHTIP_DSN не задан при сборке — отчёты об ошибках выключены")
            return
        }
        try {
            SentryAndroid.init(context) { options ->
                options.dsn = dsn
                options.isSendDefaultPii = false
                options.environment = "${BuildConfig.FLAVOR}-${BuildConfig.BUILD_TYPE}"
                options.release = "${BuildConfig.APPLICATION_ID}@${BuildConfig.VERSION_NAME}+${BuildConfig.VERSION_CODE}"
                options.isAttachScreenshot = false
                options.isAttachViewHierarchy = false
                options.setTag("service", "mafia")
                options.setTag("flavor", BuildConfig.FLAVOR)
                options.beforeSend = SentryOptions.BeforeSendCallback { event: SentryEvent, _: Hint ->
                    scrubEvent(event)
                }
            }
            enabled = true
        } catch (e: Exception) {
            // Отчёты не поднялись — игра важнее отчёта, но молчать нельзя: предупреждение в лог.
            Log.w(TAG, "Не удалось инициализировать GlitchTip, отчёты об ошибках выключены", e)
        }
    }

    /** Отправить исключение (уже без сообщений) в GlitchTip. Без DSN — ничего не делает. */
    fun capture(throwable: Throwable, where: String? = null) {
        if (!enabled) return
        try {
            Sentry.captureException(scrub(throwable)) { scope ->
                if (where != null) scope.setTag("where", where)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Не удалось отправить исключение в GlitchTip (${throwable.javaClass.name})", e)
        }
    }

    /** Строка хода событий: уходит вместе со следующим отчётом. Имён игроков сюда не писать. */
    fun breadcrumb(message: String) {
        if (!enabled) return
        try {
            Sentry.addBreadcrumb(Breadcrumb.info(message).apply { category = "mafia" })
        } catch (e: Exception) {
            Log.w(TAG, "Не удалось добавить breadcrumb в GlitchTip", e)
        }
    }

    /**
     * Наружу уходят только класс исключения и стек: сообщения (пути файлов, имена игроков,
     * ответы плееров) остаются в локальном логе. Цепочка cause — не глубже 8.
     */
    fun scrub(failure: Throwable, depth: Int = 0): Throwable {
        val scrubbed = ScrubbedException(failure.javaClass.name)
        scrubbed.stackTrace = failure.stackTrace
        val cause = failure.cause
        if (cause != null && cause !== failure && depth < 8) scrubbed.initCause(scrub(cause, depth + 1))
        return scrubbed
    }

    /**
     * Для необработанных падений SDK шлёт исключение как есть — здесь вычищаем его сообщения
     * и текст события, оставляя класс и стек.
     */
    internal fun scrubEvent(event: SentryEvent): SentryEvent {
        event.exceptions?.forEach { ex ->
            if (ex.type != ScrubbedException::class.java.simpleName) ex.value = null
        }
        event.message = null
        event.user = null
        if (event.level == null) event.level = SentryLevel.ERROR
        return event
    }

    class ScrubbedException(originalClass: String) : Exception(originalClass)
}

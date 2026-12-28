package com.serg.mafia.crash

import android.content.Context
import android.util.Log
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.serg.mafia.BuildConfig

/**
 * Реализация для flavor play.
 * Ошибки уходят в свой GlitchTip Сержа (оба flavor'а, см. [GlitchTip]) и, как раньше,
 * в Firebase Crashlytics — только в release-сборке.
 */
object CrashReporter {
    private const val TAG = "CrashReporter"

    fun init(context: Context) {
        GlitchTip.init(context)
        try {
            // Включен сбор только в release: setCrashlyticsCollectionEnabled(!BuildConfig.DEBUG)
            FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(!BuildConfig.DEBUG)
        } catch (e: Throwable) {
            Log.w(TAG, "Failed to initialize Crashlytics collection state", e)
        }
    }

    fun recordException(throwable: Throwable) {
        report(throwable, null)
    }

    /** Ошибка с контекстом «что делали» — для лога и тега where в GlitchTip. */
    fun report(throwable: Throwable, where: String?) {
        Log.w(TAG, "Caught exception${where?.let { " ($it)" } ?: ""}: ${throwable.message}", throwable)
        GlitchTip.capture(throwable, where)
        try {
            FirebaseCrashlytics.getInstance().recordException(scrub(throwable))
        } catch (e: Throwable) {
            Log.w(TAG, "Failed to report exception to Firebase Crashlytics", e)
        }
    }

    /**
     * В Crashlytics уходят только класс исключения и стек: сообщения исключений
     * (пути файлов, имена игроков, ответы плееров) остаются в локальном логе.
     */
    internal fun scrub(failure: Throwable, depth: Int = 0): Throwable = GlitchTip.scrub(failure, depth)

    fun log(message: String) {
        Log.i(TAG, message)
        GlitchTip.breadcrumb(message)
        try {
            FirebaseCrashlytics.getInstance().log(message)
        } catch (e: Throwable) {
            Log.w(TAG, "Failed to send log to Firebase Crashlytics", e)
        }
    }
}

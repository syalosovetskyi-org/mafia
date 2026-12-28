package com.serg.mafia.crash

import android.content.Context
import android.util.Log

/**
 * Реализация для flavor personal: без Firebase. Ошибки уходят только в свой
 * GlitchTip Сержа (см. [GlitchTip]); без DSN — только в локальный лог.
 */
object CrashReporter {
    private const val TAG = "CrashReporter"

    fun init(context: Context) {
        GlitchTip.init(context)
    }

    fun recordException(throwable: Throwable) {
        report(throwable, null)
    }

    /** Ошибка с контекстом «что делали» — для лога и тега where в GlitchTip. */
    fun report(throwable: Throwable, where: String?) {
        Log.w(TAG, "Caught exception${where?.let { " ($it)" } ?: ""}: ${throwable.message}", throwable)
        GlitchTip.capture(throwable, where)
    }

    fun log(message: String) {
        Log.i(TAG, message)
        GlitchTip.breadcrumb(message)
    }
}

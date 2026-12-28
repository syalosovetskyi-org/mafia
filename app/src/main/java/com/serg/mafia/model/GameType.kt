package com.serg.mafia.model

/**
 * Тип партії, який ведучий обирає на екрані підготовки.
 *
 * - [CLASSIC] — спортивна мафія за правилами ФІІМ: рівно 10 гравців.
 * - [NON_CLASSIC] — те саме ядро ФІІМ плюс Лікар, Месник і три метелики (гнучкий склад).
 * - [HOME] — домашні правила Сержа: маньяк, 4–20 гравців, ручна кількість чорних,
 *   перша ніч «у повітря». Живе в окремому рушії `com.serg.mafia.home`.
 */
enum class GameType(val code: String, val titleKey: String) {
    CLASSIC("classic", "game_type_classic"),
    NON_CLASSIC("nonclassic", "game_type_nonclassic"),
    HOME("home", "game_type_home"),
    ;

    companion object {
        val DEFAULT = CLASSIC

        /** null — якщо збережений код невідомий (його обробляє той, хто читає налаштування). */
        fun fromCode(code: String?): GameType? = entries.firstOrNull { it.code == code }
    }
}

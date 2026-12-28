package com.serg.mafia.home.ui

import com.serg.mafia.ui.*
import androidx.compose.ui.graphics.Color
import com.serg.mafia.R
import com.serg.mafia.home.Faction
import com.serg.mafia.home.Role
import com.serg.mafia.ui.BlackTeam
import com.serg.mafia.ui.ManiacTeam
import com.serg.mafia.ui.RedTeam


fun factionColor(f: Faction): Color = when (f) {
    Faction.RED -> RedTeam
    Faction.BLACK -> BlackTeam
    Faction.MANIAC -> ManiacTeam
}

fun factionKey(f: Faction): String = when (f) {
    Faction.RED -> "faction_red"
    Faction.BLACK -> "faction_black"
    Faction.MANIAC -> "faction_maniac"
}

fun rolePortrait(role: Role): Int = when (role) {
    Role.CIVILIAN -> R.drawable.role_civilian
    Role.DOCTOR -> R.drawable.role_doctor
    Role.SHERIFF -> R.drawable.role_sheriff
    Role.BUTTERFLY -> R.drawable.role_butterfly
    Role.MAFIA -> R.drawable.role_mafia
    Role.DON -> R.drawable.role_don
    Role.MANIAC -> R.drawable.role_maniac
}

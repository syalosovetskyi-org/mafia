package com.serg.mafia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role as SemanticsRole
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serg.mafia.model.GameType

/** Перемикач типу гри: «Класика» / «Не класика» / «Домашня». Спільний для обох рушіїв. */
@Composable
fun GameTypeTabs(selected: GameType, onSelect: (GameType) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Surface1)
            .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        GameType.entries.forEach { type ->
            ModeTab(
                label = t(type.titleKey),
                active = type == selected,
                modifier = Modifier.weight(1f),
            ) { onSelect(type) }
        }
    }
}

@Composable
fun ModeTab(label: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) Gold else Color.Transparent)
            .selectable(selected = active, role = SemanticsRole.Tab, onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (active) Ink else Muted,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Вибір мови інтерфейсу (українська / російська / англійська). */
@Composable
fun LanguagePicker(current: String, onLangChange: (Lang) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Lang.entries.forEach { lang ->
            val active = current == lang.code
            Text(
                lang.label,
                color = if (active) Ink else Color(0xFFEDE7F2),
                fontSize = 14.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) Gold else Surface2)
                    .selectable(selected = active, role = SemanticsRole.RadioButton) { onLangChange(lang) }
                    .padding(vertical = 12.dp),
            )
        }
    }
}

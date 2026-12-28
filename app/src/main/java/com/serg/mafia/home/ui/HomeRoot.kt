package com.serg.mafia.home.ui

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.serg.mafia.audio.Sfx
import com.serg.mafia.audio.Track
import com.serg.mafia.home.HomeGameViewModel
import com.serg.mafia.home.Phase
import com.serg.mafia.ui.ErrorRed
import com.serg.mafia.ui.Gold
import com.serg.mafia.ui.Lang
import com.serg.mafia.ui.LocalMusic
import com.serg.mafia.ui.Muted
import com.serg.mafia.ui.MusicSettingsDialog
import com.serg.mafia.ui.Surface1
import com.serg.mafia.ui.t

/** Фази «Домашньої» партії, де на екрані таємні ролі: скриншоти й превʼю заборонені. */
object HomeSecurity {
    val SECURE_PHASES = setOf(Phase.DEAL, Phase.INTRO_NIGHT, Phase.NIGHT)
    fun isSecureScreen(phase: Phase, cheatOpen: Boolean): Boolean = phase in SECURE_PHASES || cheatOpen
}

/**
 * Корінь «Домашньої» гри (правила Сержа до форку ФІІМ).
 * [gameTypeTabs] — спільний перемикач типу гри, показується на екрані підготовки.
 */
@Composable
fun HomeRoot(
    vm: HomeGameViewModel,
    onLangChange: (Lang) -> Unit,
    gameTypeTabs: @Composable () -> Unit,
) {
    val music = LocalMusic.current
    val s = vm.s
    var cheatOpen by remember { mutableStateOf(false) }
    var musicOpen by remember { mutableStateOf(false) }
    var exitOpen by remember { mutableStateOf(false) }
    var lastSfxKey by rememberSaveable { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val window = (context as? Activity)?.window
    val requiresSecure = HomeSecurity.isSecureScreen(s.phase, cheatOpen)
    DisposableEffect(requiresSecure) {
        if (requiresSecure) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }

    BackHandler(enabled = s.phase != Phase.SETUP || cheatOpen || musicOpen || exitOpen) {
        when {
            cheatOpen -> cheatOpen = false
            musicOpen -> musicOpen = false
            exitOpen -> exitOpen = false
            s.phase == Phase.DEAL && s.dealIndex > 0 -> vm.dealBack()
            s.phase == Phase.INTRO_NIGHT && s.introStepIndex > 0 -> vm.introBack()
            s.phase == Phase.NIGHT && s.nightStepIndex > 0 -> vm.nightBack()
            s.phase != Phase.SETUP -> exitOpen = true
        }
    }

    LaunchedEffect(s.phase, s.nightNumber, s.dayNumber) {
        val sfxKey = "${s.phase}_${s.nightNumber}_${s.dayNumber}"
        val playSfx = lastSfxKey != sfxKey
        if (playSfx) lastSfxKey = sfxKey
        when (s.phase) {
            Phase.SETUP -> music.stop()
            Phase.DEAL -> music.play(Track.NIGHT)
            Phase.INTRO_NIGHT, Phase.NIGHT -> {
                music.play(Track.NIGHT)
                if (playSfx) music.sfx(Sfx.GONG)
            }
            Phase.MORNING -> {
                music.play(Track.DAY)
                if (playSfx) {
                    if (s.lastNight.killed.isEmpty()) music.sfx(Sfx.MORNING) else music.sfx(Sfx.SHOT)
                }
            }
            Phase.INTRO_DAY, Phase.DAY, Phase.GAME_OVER -> music.play(Track.DAY)
            Phase.VOTE -> music.play(Track.VOTE)
        }
    }

    Box(Modifier.fillMaxSize()) {
        when (s.phase) {
            Phase.SETUP -> SetupScreen(vm, onLangChange, gameTypeTabs)
            Phase.DEAL -> DealScreen(vm)
            Phase.INTRO_NIGHT -> IntroNightScreen(vm)
            Phase.INTRO_DAY -> if (s.speakerId != null) SpeechScreen(vm, intro = true) else EmptySpeechScreen(vm)
            Phase.NIGHT -> NightScreen(vm)
            Phase.MORNING -> MorningScreen(vm)
            Phase.DAY -> if (s.speakerId != null) SpeechScreen(vm, intro = false) else EmptySpeechScreen(vm)
            Phase.VOTE -> VoteScreen(vm)
            Phase.GAME_OVER -> GameOverScreen(vm)
        }

        Box(
            Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 4.dp, end = 4.dp),
        ) {
            Row {
                if (s.phase != Phase.SETUP) {
                    HomeHeaderIconButton({ exitOpen = true }, Icons.Filled.Home, t("to_setup"))
                }
                if (s.phase != Phase.SETUP && s.phase != Phase.DEAL) {
                    HomeHeaderIconButton({ cheatOpen = true }, Icons.AutoMirrored.Filled.List, t("home_cheatsheet"))
                }
                HomeHeaderIconButton({ musicOpen = true }, Icons.Filled.MusicNote, t("music"))
            }
        }
    }

    if (cheatOpen) CheatSheetDialog(vm) { cheatOpen = false }
    if (musicOpen) MusicSettingsDialog { musicOpen = false }
    if (exitOpen) {
        AlertDialog(
            onDismissRequest = { exitOpen = false },
            containerColor = Surface1,
            title = { Text(t("exit_title"), color = Color(0xFFEDE7F2)) },
            text = { Text(t("home_exit_body"), color = Muted) },
            confirmButton = {
                TextButton(onClick = {
                    vm.backToSetup()
                    exitOpen = false
                }) { Text(t("exit_yes"), color = ErrorRed) }
            },
            dismissButton = {
                TextButton(onClick = { exitOpen = false }) { Text(t("exit_no"), color = Gold) }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeHeaderIconButton(onClick: () -> Unit, icon: ImageVector, text: String) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(text) } },
        state = rememberTooltipState(),
    ) {
        IconButton(onClick = onClick) {
            Icon(icon, contentDescription = text, tint = Gold)
        }
    }
}

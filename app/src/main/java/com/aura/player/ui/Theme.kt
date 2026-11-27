package com.aura.player.ui
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.aura.player.settings.ThemeMode

private val AuraPurple = Color(0xFF9B7BFF)
private val AuraDark = darkColorScheme(primary = AuraPurple, secondary = Color(0xFF65D8C4), background = Color(0xFF0B0910), surface = Color(0xFF17131F))
private val AuraLight = lightColorScheme(primary = Color(0xFF6442A8), secondary = Color(0xFF006E61), background = Color(0xFFFFFBFF), surface = Color(0xFFFFFBFF))
private val AuraSeasonal = darkColorScheme(primary = Color(0xFFFFA7D8), secondary = Color(0xFF78DDC8), background = Color(0xFF120B1B), surface = Color(0xFF21142E))
@Composable fun AuraTheme(mode: ThemeMode, content: @Composable () -> Unit) { MaterialTheme(colorScheme = when (mode) { ThemeMode.DARK_AURORA -> AuraDark; ThemeMode.LIGHT_PEARL -> AuraLight; ThemeMode.SEASONAL -> AuraSeasonal }, content = content) }

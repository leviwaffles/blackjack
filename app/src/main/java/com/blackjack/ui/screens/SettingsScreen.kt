package com.blackjack.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.RadioButton
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import com.blackjack.data.TableStyle
import com.blackjack.engine.ChipSet
import com.blackjack.ui.components.Chip
import com.blackjack.ui.components.chipLabel
import com.blackjack.ui.theme.tableColors
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blackjack.data.DealSpeed
import com.blackjack.data.Settings
import com.blackjack.data.ThemeMode
import com.blackjack.engine.BlackjackPayout
import com.blackjack.engine.DoubleRule
import com.blackjack.engine.GameRules
import com.blackjack.engine.Phase
import com.blackjack.ui.BlackjackViewModel
import com.blackjack.ui.components.Page
import com.blackjack.ui.components.SectionTitle
import com.blackjack.ui.components.chips
import com.blackjack.ui.theme.LocalTableColors

@Composable
fun SettingsScreen(vm: BlackjackViewModel, onBack: () -> Unit) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val r = s.rules
    fun rules(f: (GameRules) -> GameRules) = vm.updateSettings { it.copy(rules = f(it.rules)) }
    fun set(f: (Settings) -> Settings) = vm.updateSettings(f)
    val midRound = ui?.game?.phase.let { it != null && it != Phase.Betting }

    Page("Settings", onBack) {
        SectionTitle("Table rules")
        if (midRound) {
            Text(
                "Rule changes take effect from the next hand.",
                style = MaterialTheme.typography.bodySmall,
                color = LocalTableColors.current.accent,
            )
        }
        Group {
            Choice("Decks", GameRules.DECK_OPTIONS, r.decks, { it.toString() }) { v -> rules { it.copy(decks = v) } }
            Choice("Blackjack pays", BlackjackPayout.entries, r.blackjackPayout, { it.label }) { v -> rules { it.copy(blackjackPayout = v) } }
            Choice("Double down on", DoubleRule.entries, r.doubleRule, { it.label }) { v -> rules { it.copy(doubleRule = v) } }
            Choice("Table minimum", GameRules.MIN_BET_OPTIONS, r.minBet, { chipLabel(it) }) { v ->
                rules { it.copy(minBet = v, maxBet = maxOf(it.maxBet, v * 10)) }
            }
            Choice("Table maximum", GameRules.MAX_BET_OPTIONS.filter { it >= r.minBet * 10 }, r.maxBet, { chipLabel(it) }) { v ->
                rules { it.copy(maxBet = v) }
            }
            Toggle("Dealer hits soft 17", "Off: dealer stands on all 17s", r.dealerHitsSoft17) { v -> rules { it.copy(dealerHitsSoft17 = v) } }
            Toggle("Double after split", null, r.doubleAfterSplit) { v -> rules { it.copy(doubleAfterSplit = v) } }
            Toggle("Split unlike tens", "e.g. split K-Q, not only K-K", r.splitUnlikeTens) { v -> rules { it.copy(splitUnlikeTens = v) } }
            Toggle("Late surrender", "Give up half the bet after the dealer peeks", r.lateSurrender) { v -> rules { it.copy(lateSurrender = v) } }
        }

        SectionTitle("Chips")
        Group {
            ChipSet.entries.forEach { set ->
                ChipSetRow(set, selected = set == r.chipSet) { rules { it.withChipSet(set) } }
            }
        }

        SectionTitle("Play")
        Group {
            Choice("Deal speed", DealSpeed.entries, s.speed, { it.label }) { v -> set { it.copy(speed = v) } }
            Toggle("Strategy hints", "Shows the basic-strategy move", s.hints) { v -> set { it.copy(hints = v) } }
            Toggle("Trainer mode", "Flags moves that differ from basic strategy", s.trainer) { v -> set { it.copy(trainer = v) } }
            Toggle("Show running count", "Hi-Lo running and true count", s.showCount) { v -> set { it.copy(showCount = v) } }
        }

        SectionTitle("Feedback")
        Group {
            Toggle("Haptics", null, s.haptics) { v -> set { it.copy(haptics = v) } }
            Toggle("Sound effects", null, s.sound) { v -> set { it.copy(sound = v) } }
        }

        SectionTitle("Appearance")
        Group {
            Choice("Theme", ThemeMode.entries, s.theme, { it.label }) { v -> set { it.copy(theme = v) } }
            Text("Table", style = MaterialTheme.typography.bodyLarge, color = LocalTableColors.current.onFelt, modifier = Modifier.padding(top = 8.dp))
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp).selectableGroup(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TableStyle.entries.forEach { style ->
                    StyleSwatch(style, selected = style == s.tableStyle, Modifier.weight(1f)) { set { it.copy(tableStyle = style) } }
                }
            }
        }
    }
}

/** One chip set: its name, table limits and the four chips. */
@Composable
private fun ChipSetRow(set: ChipSet, selected: Boolean, onSelect: () -> Unit) {
    val c = LocalTableColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(12.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .then(if (selected) Modifier.border(2.dp, c.accent, RoundedCornerShape(12.dp)) else Modifier)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("chipSet_${set.name}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(set.label, style = MaterialTheme.typography.bodyLarge, color = c.onFelt)
            Text(
                "Table ${chips(set.minBet)}–${chips(set.maxBet)}",
                style = MaterialTheme.typography.bodySmall,
                color = c.onFeltMuted,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
            set.values.forEach { Chip(it, 34.dp) }
        }
    }
}

/** A small felt sample for a table style, in the current light/dark mode. */
@Composable
private fun StyleSwatch(style: TableStyle, selected: Boolean, modifier: Modifier, onSelect: () -> Unit) {
    val current = LocalTableColors.current
    val t = tableColors(style, current.isDark)
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(4.dp)
            .testTag("tableStyle_${style.name}"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(t.feltCenter, t.felt)))
                .border(if (selected) 3.dp else 1.dp, if (selected) current.accent else current.feltLine, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(16.dp, 22.dp).clip(RoundedCornerShape(3.dp)).background(t.cardBack))
        }
        Spacer(Modifier.height(4.dp))
        Text(style.label, fontSize = 10.sp, color = if (selected) current.accent else current.onFeltMuted, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun Group(content: @Composable () -> Unit) {
    val c = LocalTableColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.panel.copy(alpha = if (c.isDark) 0.6f else 0.9f))
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) { content() }
}

@Composable
private fun Toggle(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalTableColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = c.onFelt)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.onFeltMuted)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun <T> Choice(title: String, options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    val c = LocalTableColors.current
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = c.onFelt)
        Spacer(Modifier.height(6.dp))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, option ->
                SegmentedButton(
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                    modifier = Modifier.heightIn(min = 48.dp),
                    icon = {},
                ) {
                    Text(label(option), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                }
            }
        }
    }
}

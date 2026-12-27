package com.blackjack.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blackjack.ui.BlackjackViewModel
import com.blackjack.ui.components.Page
import com.blackjack.ui.components.SectionTitle
import com.blackjack.ui.components.chips
import com.blackjack.ui.components.signed
import com.blackjack.ui.theme.LocalTableColors
import java.util.Locale

@Composable
fun StatsScreen(vm: BlackjackViewModel, onBack: () -> Unit) {
    val s by vm.stats.collectAsStateWithLifecycle()
    var confirm by rememberSaveable { mutableStateOf(false) }
    fun pct(v: Double) = String.format(Locale.US, "%.1f%%", v)

    Page("Stats", onBack) {
        SectionTitle("Hands")
        StatGroup(
            "Hands played" to chips(s.handsPlayed),
            "Won" to "${chips(s.wins)} · ${pct(s.pct(s.wins))}",
            "Lost" to "${chips(s.losses)} · ${pct(s.pct(s.losses))}",
            "Pushed" to "${chips(s.pushes)} · ${pct(s.pct(s.pushes))}",
            "Blackjacks" to chips(s.blackjacks),
            "Surrenders" to chips(s.surrenders),
        )
        SectionTitle("Chips")
        StatGroup(
            "Biggest win (one round)" to signed(s.biggestWin),
            "Biggest bankroll" to chips(s.biggestBankroll),
            "Refills" to chips(s.refills),
        )
        SectionTitle("Streaks (by round)")
        StatGroup(
            "Current" to when {
                s.currentStreak > 0 -> "${s.currentStreak} won"
                s.currentStreak < 0 -> "${-s.currentStreak} lost"
                else -> "—"
            },
            "Best winning streak" to chips(s.bestWinStreak),
            "Longest losing streak" to chips(s.worstLossStreak),
        )
        SectionTitle("Trainer")
        StatGroup(
            "Decisions graded" to chips(s.trainerDecisions),
            "Basic strategy accuracy" to if (s.trainerDecisions == 0) "—" else pct(s.trainerAccuracy),
        )
        OutlinedButton(
            onClick = { confirm = true },
            modifier = Modifier.fillMaxWidth().height(52.dp).padding(top = 4.dp),
        ) { Text("Reset stats") }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Reset all stats?") },
            text = { Text("This clears every count, streak and the trainer record. Your chips are not affected.") },
            confirmButton = {
                TextButton(onClick = { vm.resetStats(); confirm = false }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun StatGroup(vararg rows: Pair<String, String>) {
    val c = LocalTableColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.panel.copy(alpha = if (c.isDark) 0.6f else 0.9f))
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        rows.forEach { (label, value) ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, color = c.onFeltMuted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(value, color = c.onFelt, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

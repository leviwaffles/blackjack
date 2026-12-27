package com.blackjack.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.blackjack.ui.theme.LocalTableColors
import java.util.Locale

fun chips(n: Int): String = String.format(Locale.US, "%,d", n)

/** "+150", "−100", "±0" with a real minus sign. */
fun signed(n: Int): String = when {
    n > 0 -> "+${chips(n)}"
    n < 0 -> "−${chips(-n)}"
    else -> "±0"
}

/** The felt: a soft radial light in the middle of the table colour. */
@Composable
fun FeltBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val c = LocalTableColors.current
    Box(
        modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(c.feltCenter, c.felt), radius = 1600f)),
    ) { content() }
}

@Composable
fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color = LocalTableColors.current.onFelt
    IconButton(onClick = onClick, modifier = modifier.semantics { contentDescription = "Back" }) {
        Canvas(Modifier.size(20.dp)) {
            val w = size.width
            val stroke = 2.4.dp.toPx()
            drawLine(color, Offset(w * 0.62f, w * 0.15f), Offset(w * 0.28f, w * 0.5f), stroke, StrokeCap.Round)
            drawLine(color, Offset(w * 0.28f, w * 0.5f), Offset(w * 0.62f, w * 0.85f), stroke, StrokeCap.Round)
        }
    }
}

/** A plain full-screen page with a back button and a title, used by Stats, Settings and How to Play. */
@Composable
fun Page(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalTableColors.current
    FeltBackground {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                BackButton(onBack)
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    color = c.onFelt,
                    modifier = Modifier.semantics { heading() },
                )
            }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    content()
                    Spacer(Modifier.size(24.dp))
                }
            }
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        color = LocalTableColors.current.accent,
        modifier = Modifier.padding(top = 8.dp).semantics { heading() },
    )
}

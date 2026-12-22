package com.irongrid.app.ui.screens.training

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.irongrid.app.domain.Format
import com.irongrid.app.timer.RestTimerState
import com.irongrid.app.ui.components.SecondaryButton
import com.irongrid.app.ui.theme.CardShape
import com.irongrid.app.ui.theme.IronColors
import com.irongrid.app.ui.theme.NumberStyles
import com.irongrid.app.ui.theme.PillShape
import kotlinx.coroutines.delay

/** Remaining time, updated a few times per second so that the display never skips a second. */
@Composable
fun rememberRemainingMillis(state: RestTimerState): Long {
    val remaining by produceState(state.remainingMillis(), state) {
        while (true) {
            value = state.remainingMillis()
            if (value <= 0) break
            delay(200)
        }
    }
    return remaining
}

/** Rounded up, so the display starts at the full time and reaches 0:00 exactly at the end. */
fun remainingSeconds(millis: Long): Long = (millis + 999) / 1000

@Composable
fun RestTimerBar(state: RestTimerState, onAdjust: (Int) -> Unit, onSkip: () -> Unit, modifier: Modifier = Modifier) {
    val remaining = rememberRemainingMillis(state)
    Column(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(IronColors.Elevated)
            .border(1.dp, IronColors.SilhouetteOutline, CardShape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Pause", style = MaterialTheme.typography.labelSmall, color = IronColors.TextSecondary)
                Text(Format.clock(remainingSeconds(remaining)), style = NumberStyles.Large, color = IronColors.TextPrimary)
            }
            SecondaryButton("−15 s", { onAdjust(-15) })
            SecondaryButton("+30 s", { onAdjust(30) })
            SecondaryButton("Skip", onSkip, contentColor = IronColors.Blue)
        }
        Box(Modifier.fillMaxWidth().height(4.dp).clip(PillShape).background(IronColors.Border)) {
            val share = (remaining.toFloat() / state.totalMillis).coerceIn(0f, 1f)
            if (share > 0f) Box(Modifier.fillMaxWidth(share).height(4.dp).clip(PillShape).background(IronColors.Green))
        }
    }
}

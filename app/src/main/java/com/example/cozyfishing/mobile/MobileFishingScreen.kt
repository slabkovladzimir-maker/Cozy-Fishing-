package com.example.cozyfishing.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cozyfishing.shared.*

@Composable
fun MobileFishingScreen(engine: FishingEngine) {
    val state by engine.state.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E213A))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AssistChip(
                onClick = { engine.cycleTimeOfDay() },
                label = { Text("Время: ${state.timeOfDay.label}", color = Color.White) }
            )
            Text(
                text = "Поймано: ${state.totalCaught}",
                color = Color(0xFF81C784),
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { engine.changeDepth(-1) }) { Text("-1м") }
            Text(
                text = "  Глубина: ${state.depth} / ${state.maxUnlockedDepth} м  ",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Button(onClick = { engine.changeDepth(1) }) { Text("+1м") }
        }

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = state.statusText,
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(16.dp))

        LinearProgressIndicator(
            progress = { state.tension.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(16.dp),
            color = when {
                state.tension > 0.8f -> Color(0xFFFF5252)
                state.tension > 0.5f -> Color(0xFFFFCA28)
                else -> Color(0xFF66BB6A)
            },
            trackColor = Color.White.copy(alpha = 0.2f)
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text("Журнал улова:", color = Color(0xFF90CAF9), modifier = Modifier.align(Alignment.Start))
        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
            items(state.journal) { record ->
                Text(
                    text = "• ${record.fish.name} (${record.fish.rarity}) — ${record.weightKg} кг на ${record.depth} м",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .background(Color(0xFF1E88E5), RoundedCornerShape(20.dp))
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            engine.onMainActionDown()
                            tryAwaitRelease()
                            engine.onMainActionUp()
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = when (state.phase) {
                    GamePhase.IDLE, GamePhase.CAUGHT, GamePhase.ESCAPED -> "ЗАБРОСИТЬ"
                    GamePhase.BITE -> "ПОДСЕЧЬ!"
                    GamePhase.REELING -> "УДЕРЖИВАЙ / ОТПУСКАЙ"
                    else -> "ЖДЁМ..."
                },
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

package com.example.cozyfishing.wear

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.*
import com.example.cozyfishing.shared.*

@Composable
fun WearFishingScreen(engine: FishingEngine) {
    val state by engine.state.collectAsState()
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(state.hapticEvent) {
        val event = state.hapticEvent ?: return@LaunchedEffect
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        val millis = when (event) {
            HapticType.BITE -> 250L
            HapticType.TENSION_WARN -> 40L
            HapticType.CAUGHT -> 400L
            HapticType.SNAP -> 150L
        }
        vibrator?.vibrate(VibrationEffect.createOneShot(millis, VibrationEffect.DEFAULT_AMPLITUDE))
        engine.consumeHaptic()
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B192C))
            .onRotaryScrollEvent { event ->
                if (event.verticalScrollPixels > 0) engine.changeDepth(1)
                else engine.changeDepth(-1)
                true
            }
            .focusRequester(focusRequester)
            .focusable()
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
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            drawArc(
                color = Color.White.copy(alpha = 0.15f),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
            )
            val tensionColor = when {
                state.tension > 0.8f -> Color(0xFFFF4C4C)
                state.tension > 0.5f -> Color(0xFFFFC107)
                else -> Color(0xFF4CAF50)
            }
            drawArc(
                color = tensionColor,
                startAngle = 135f,
                sweepAngle = 270f * state.tension.coerceIn(0f, 1f),
                useCenter = false,
                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp)
        ) {
            Text(
                text = "${state.timeOfDay.label} • ${state.depth}/${state.maxUnlockedDepth}м",
                fontSize = 11.sp,
                color = Color(0xFF90CAF9)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = state.statusText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            if (state.phase == GamePhase.REELING) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Осталось: ${"%.1f".format(state.fishDistance)} м",
                    fontSize = 12.sp,
                    color = Color(0xFFB0BEC5)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Улов: ${state.totalCaught}",
                fontSize = 11.sp,
                color = Color(0xFF81C784)
            )
        }
    }
}

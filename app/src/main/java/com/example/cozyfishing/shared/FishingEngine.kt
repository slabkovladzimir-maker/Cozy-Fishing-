package com.example.cozyfishing.shared

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlin.math.roundToInt
import kotlin.random.Random

enum class GamePhase {
    IDLE,       // Готов к забросу
    CASTING,    // Заброс / погружение на глубину
    WAITING,    // Ожидание поклёвки
    BITE,       // Поклёвка! Нужно успеть подсечь
    REELING,    // Вываживание (контроль натяжения)
    CAUGHT,     // Улов пойман
    ESCAPED     // Срыв или обрыв лески
}

enum class TimeOfDay(val label: String) {
    MORNING("Утро"),
    DAY("День"),
    EVENING("Вечер"),
    NIGHT("Ночь")
}

data class Fish(
    val id: String,
    val name: String,
    val minDepth: Int,
    val maxDepth: Int,
    val weightRange: ClosedFloatingPointRange<Float>,
    val strength: Float,
    val rarity: String,
    val activeTime: TimeOfDay? = null
)

data class CaughtRecord(
    val fish: Fish,
    val weightKg: Float,
    val depth: Int
)

data class FishingUiState(
    val phase: GamePhase = GamePhase.IDLE,
    val depth: Int = 5,
    val maxUnlockedDepth: Int = 10,
    val tension: Float = 0f,
    val fishDistance: Float = 0f,
    val activeFish: Fish? = null,
    val lastCatch: CaughtRecord? = null,
    val statusText: String = "Нажмите, чтобы забросить",
    val timeOfDay: TimeOfDay = TimeOfDay.DAY,
    val totalCaught: Int = 0,
    val journal: List<CaughtRecord> = emptyList(),
    val hapticEvent: HapticType? = null
)

enum class HapticType { BITE, TENSION_WARN, CAUGHT, SNAP }

class FishingEngine(private val scope: CoroutineScope) {

    private val allFish = listOf(
        Fish("perch", "Окунь", 1, 10, 0.2f..1.1f, 0.35f, "Обычная"),
        Fish("crucian", "Карась", 1, 8, 0.3f..1.5f, 0.30f, "Обычная", TimeOfDay.MORNING),
        Fish("pike", "Щука", 3, 18, 1.2f..6.5f, 0.65f, "Редкая"),
        Fish("zander", "Судак", 6, 25, 1.0f..5.0f, 0.60f, "Редкая", TimeOfDay.EVENING),
        Fish("catfish", "Сом", 12, 40, 5.0f..28.0f, 0.90f, "Трофей", TimeOfDay.NIGHT),
        Fish("sturgeon", "Осётр", 20, 50, 8.0f..35.0f, 1.05f, "Легендарная")
    )

    private val _state = MutableStateFlow(FishingUiState())
    val state: StateFlow<FishingUiState> = _state.asStateFlow()

    private var loopJob: Job? = null
    private var isPulling = false

    fun changeDepth(delta: Int) {
        if (_state.value.phase != GamePhase.IDLE) return
        _state.update { s ->
            val next = (s.depth + delta).coerceIn(1, s.maxUnlockedDepth)
            s.copy(depth = next, statusText = "Глубина: $next м")
        }
    }

    fun cycleTimeOfDay() {
        if (_state.value.phase != GamePhase.IDLE) return
        val values = TimeOfDay.entries
        _state.update { s ->
            val next = values[(s.timeOfDay.ordinal + 1) % values.size]
            s.copy(timeOfDay = next)
        }
    }

    fun onMainActionDown() {
        isPulling = true
        when (_state.value.phase) {
            GamePhase.IDLE, GamePhase.CAUGHT, GamePhase.ESCAPED -> startCast()
            GamePhase.BITE -> hookFish()
            else -> Unit
        }
    }

    fun onMainActionUp() {
        isPulling = false
    }

    private fun startCast() {
        loopJob?.cancel()
        loopJob = scope.launch {
            val targetDepth = _state.value.depth
            _state.update {
                it.copy(
                    phase = GamePhase.CASTING,
                    tension = 0f,
                    lastCatch = null,
                    statusText = "Заброс на $targetDepth м..."
                )
            }
            delay(900)

            _state.update {
                it.copy(
                    phase = GamePhase.WAITING,
                    statusText = "Ждём поклёвку..."
                )
            }

            delay(Random.nextLong(2000, 6000))

            val fish = pickFish(targetDepth, _state.value.timeOfDay)
            _state.update {
                it.copy(
                    phase = GamePhase.BITE,
                    activeFish = fish,
                    statusText = "КЛЮЁТ! Подсекай!",
                    hapticEvent = HapticType.BITE
                )
            }

            delay(1400)
            if (_state.value.phase == GamePhase.BITE) {
                _state.update {
                    it.copy(
                        phase = GamePhase.ESCAPED,
                        activeFish = null,
                        statusText = "Рыба сорвалась..."
                    )
                }
            }
        }
    }

    private fun hookFish() {
        val fish = _state.value.activeFish ?: return
        loopJob?.cancel()
        loopJob = scope.launch {
            var distance = _state.value.depth.toFloat().coerceAtLeast(4f)
            var tension = 0.25f

            _state.update {
                it.copy(
                    phase = GamePhase.REELING,
                    fishDistance = distance,
                    tension = tension,
                    statusText = "Тяни! Удерживай натяжение"
                )
            }

            while (isActive && _state.value.phase == GamePhase.REELING) {
                delay(50)

                val fishBurst = if (Random.nextFloat() < 0.15f) fish.strength * 0.045f else fish.strength * 0.015f

                if (isPulling) {
                    tension += 0.022f + fishBurst
                    distance -= 0.18f
                } else {
                    tension -= 0.028f
                    distance += fish.strength * 0.04f
                }

                tension = tension.coerceIn(0f, 1.05f)

                if (tension >= 1.0f) {
                    _state.update {
                        it.copy(
                            phase = GamePhase.ESCAPED,
                            tension = 1f,
                            activeFish = null,
                            statusText = "Леска оборвалась!",
                            hapticEvent = HapticType.SNAP
                        )
                    }
                    break
                }

                if (distance <= 0f) {
                    val weight = ((Random.nextFloat() * (fish.weightRange.endInclusive - fish.weightRange.start) + fish.weightRange.start) * 100).roundToInt() / 100f
                    val record = CaughtRecord(fish, weight, _state.value.depth)
                    val newTotal = _state.value.totalCaught + 1
                    val newMaxDepth = (10 + (newTotal / 3) * 5).coerceAtMost(50)

                    _state.update {
                        it.copy(
                            phase = GamePhase.CAUGHT,
                            tension = 0f,
                            fishDistance = 0f,
                            lastCatch = record,
                            totalCaught = newTotal,
                            maxUnlockedDepth = newMaxDepth,
                            journal = (listOf(record) + it.journal).take(50),
                            statusText = "Поймано: ${fish.name} ($weight кг)!",
                            hapticEvent = HapticType.CAUGHT
                        )
                    }
                    break
                }

                val warn = if (tension > 0.8f) HapticType.TENSION_WARN else null
                _state.update {
                    it.copy(
                        tension = tension,
                        fishDistance = distance.coerceAtLeast(0f),
                        hapticEvent = warn
                    )
                }
            }
        }
    }

    private fun pickFish(depth: Int, time: TimeOfDay): Fish {
        val candidates = allFish.filter { depth in it.minDepth..it.maxDepth }
        val pool = candidates.flatMap { fish ->
            if (fish.activeTime == time) listOf(fish, fish) else listOf(fish)
        }
        return (pool.ifEmpty { allFish }).random()
    }

    fun consumeHaptic() {
        _state.update { it.copy(hapticEvent = null) }
    }
}

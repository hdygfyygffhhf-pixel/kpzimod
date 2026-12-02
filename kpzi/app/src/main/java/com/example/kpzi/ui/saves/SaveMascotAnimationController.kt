package com.example.kpzi.ui.saves

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Custom Compose animation controller for the Save Manager ("เซฟเกม") screen.
 * Coordinates:
 * - Subtle idle breathing for the character mascot
 * - Periodic realistic ear-twitching bursts for the cozy cat
 * - Rhythmic head-bobbing and subtle tilt for the farm chicken
 * - Tap-triggered spring reactions without forcing layout recompositions
 */
@Stable
internal class SaveMascotAnimationController(
    private val scope: CoroutineScope,
    private val mascotBreathState: State<Float>,
    private val catLeftEarAnim: Animatable<Float, AnimationVector1D>,
    private val catRightEarAnim: Animatable<Float, AnimationVector1D>,
    private val catTailSwayState: State<Float>,
    private val chickenBobState: State<Float>,
    private val chickenTiltState: State<Float>,
    private val mascotTapAnim: Animatable<Float, AnimationVector1D>,
    private val chickenHopAnim: Animatable<Float, AnimationVector1D>,
    private val motionEnabled: Boolean = true,
) {
    /** Normalized breathing wave [-1f..1f] for smooth character torso/chest expansion. */
    val mascotBreathWave: Float
        get() = mascotBreathState.value

    val mascotBreathScaleX: Float
        get() = 1f - mascotBreathWave * 0.014f

    val mascotBreathScaleY: Float
        get() = (1f + mascotBreathWave * 0.028f) * mascotTapAnim.value

    val mascotBreathOffsetY: Float
        get() = -mascotBreathWave * 1.8f

    /** Cat left & right ear rotation in degrees (negative/positive twitch burst). */
    val catLeftEarTwitchDeg: Float
        get() = catLeftEarAnim.value

    val catRightEarTwitchDeg: Float
        get() = catRightEarAnim.value

    val catBodyBreathScaleY: Float
        get() = 1f + mascotBreathWave * 0.022f

    val catTailSwayDeg: Float
        get() = catTailSwayState.value

    /** Chicken vertical head-bobbing offset in pixels-per-dp scale and head tilt in degrees. */
    val chickenHeadBobY: Float
        get() = chickenBobState.value + chickenHopAnim.value

    val chickenHeadTiltDeg: Float
        get() = chickenTiltState.value

    val chickenBreathScaleY: Float
        get() = 1f + mascotBreathWave * 0.024f

    /** Triggers an adorable synchronized reaction across mascot, cat ears, and chicken. */
    fun triggerCuteReaction() {
        if (!motionEnabled) return
        scope.launch {
            mascotTapAnim.animateTo(
                targetValue = 1.09f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
            mascotTapAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessLow,
                ),
            )
        }
        scope.launch {
            catLeftEarAnim.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 420
                    -22f at 70 using FastOutSlowInEasing
                    5f at 150
                    -15f at 240
                    0f at 420
                },
            )
        }
        scope.launch {
            delay(55L)
            catRightEarAnim.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 390
                    20f at 65 using FastOutSlowInEasing
                    -4f at 145
                    13f at 230
                    0f at 390
                },
            )
        }
        scope.launch {
            chickenHopAnim.animateTo(
                targetValue = -5.5f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
            chickenHopAnim.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }
}

@Composable
internal fun rememberSaveMascotAnimationController(): SaveMascotAnimationController {
    val scope = rememberCoroutineScope()
    if (!LocalSaveMotion.current) {
        return remember(scope) {
            val idle = mutableStateOf(0f)
            SaveMascotAnimationController(scope, idle, Animatable(0f), Animatable(0f), idle, idle, idle,
                Animatable(1f), Animatable(0f), motionEnabled = false)
        }
    }
    val infiniteTransition = rememberInfiniteTransition(label = "save_mascot_controller")

    // 1. Subtle idle breathing curve [-1f..1f]
    val mascotBreathState = infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "mascot_idle_breathing",
    )

    // 2. Gentle tail sway for the curled sleeping cat
    val catTailSwayState = infiniteTransition.animateFloat(
        initialValue = -6f,
        targetValue = 7f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "cat_tail_sway",
    )

    // 3. Rhythmic chicken head-bobbing using Compose keyframes
    val chickenBobState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 2200
                0f at 0 using FastOutSlowInEasing
                2.6f at 260 using FastOutSlowInEasing
                -0.8f at 500 using FastOutSlowInEasing
                2.1f at 740 using FastOutSlowInEasing
                0f at 1050 using LinearEasing
                0f at 2200
            },
            repeatMode = RepeatMode.Restart,
        ),
        label = "chicken_head_bob",
    )

    // Subtle chicken head tilt synchronized with head-bobbing
    val chickenTiltState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 2200
                0f at 0
                7.5f at 260 using FastOutSlowInEasing
                -2.5f at 500 using FastOutSlowInEasing
                5.5f at 740 using FastOutSlowInEasing
                0f at 1050
                0f at 2200
            },
            repeatMode = RepeatMode.Restart,
        ),
        label = "chicken_head_tilt",
    )

    // 4. Cat ear-twitch Animatables with natural periodic twitch bursts
    val catLeftEarAnim = remember { Animatable(0f) }
    val catRightEarAnim = remember { Animatable(0f) }
    val mascotTapAnim = remember { Animatable(1f) }
    val chickenHopAnim = remember { Animatable(0f) }

    LaunchedEffect(catLeftEarAnim, catRightEarAnim) {
        var cycle = 0
        while (true) {
            delay(if (cycle % 2 == 0) 2700L else 3600L)
            if (cycle % 3 != 1) {
                launch {
                    catLeftEarAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = keyframes {
                            durationMillis = 460
                            -20f at 70 using FastOutSlowInEasing
                            4f at 150
                            -14f at 240
                            0f at 460
                        },
                    )
                }
            }
            if (cycle % 2 == 0) {
                delay(80L)
                launch {
                    catRightEarAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = keyframes {
                            durationMillis = 420
                            19f at 65 using FastOutSlowInEasing
                            -3f at 145
                            12f at 235
                            0f at 420
                        },
                    )
                }
            }
            cycle++
        }
    }

    return remember(
        scope,
        mascotBreathState,
        catLeftEarAnim,
        catRightEarAnim,
        catTailSwayState,
        chickenBobState,
        chickenTiltState,
        mascotTapAnim,
        chickenHopAnim,
    ) {
        SaveMascotAnimationController(
            scope = scope,
            mascotBreathState = mascotBreathState,
            catLeftEarAnim = catLeftEarAnim,
            catRightEarAnim = catRightEarAnim,
            catTailSwayState = catTailSwayState,
            chickenBobState = chickenBobState,
            chickenTiltState = chickenTiltState,
            mascotTapAnim = mascotTapAnim,
            chickenHopAnim = chickenHopAnim,
        )
    }
}

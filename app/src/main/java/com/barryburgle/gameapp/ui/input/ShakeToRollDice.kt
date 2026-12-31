package com.barryburgle.gameapp.ui.input

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import com.barryburgle.gameapp.R
import com.barryburgle.gameapp.model.enums.DaygameDiceEnum
import com.barryburgle.gameapp.ui.utilities.dialog.TrackDialogOverlay
import kotlinx.coroutines.delay
import kotlin.math.sqrt

private const val SHAKE_G_FORCE_THRESHOLD = 2.7f
private const val SHAKE_DEBOUNCE_MILLIS = 2500L
// dice_roll.gif is 150 frames at 20ms each
private const val DICE_ROLL_DURATION_MILLIS = 3000L

/**
 * Shared state for the Daygame Dice roll, so both shaking the phone and tapping
 * the Roll Dice button play the same GIF overlay and result toast.
 */
@Stable
class DiceRollState {
    internal var rollRequest by mutableIntStateOf(0)
        private set
    internal var gifStarted by mutableStateOf(false)
        private set
    internal var rollingResult by mutableStateOf<DaygameDiceEnum?>(null)
        private set
    private var rolling by mutableStateOf(false)

    val isRolling: Boolean
        get() = rolling

    fun roll() {
        if (rolling) return
        rollingResult = DaygameDiceEnum.random()
        gifStarted = false
        rolling = true
        rollRequest++
    }

    internal fun onGifStarted() {
        gifStarted = true
    }

    internal fun finish() {
        rolling = false
        gifStarted = false
        rollingResult = null
    }

    internal fun cancel() {
        if (rolling) finish()
    }
}

@Composable
fun rememberDiceRollState(): DiceRollState = remember { DiceRollState() }

@Composable
fun ShakeToRollDice(
    enabled: Boolean,
    state: DiceRollState = rememberDiceRollState()
) {
    val context = LocalContext.current
    val currentContext by rememberUpdatedState(context)

    LaunchedEffect(state.rollRequest, state.gifStarted) {
        if (state.isRolling && state.gifStarted) {
            // the GIF is exactly DICE_ROLL_DURATION_MILLIS long: let it finish,
            // then toast while the overlay is removed and the background unblurs
            delay(DICE_ROLL_DURATION_MILLIS)
            val result = state.rollingResult
            state.finish()
            result?.let { extracted ->
                Toast.makeText(
                    currentContext,
                    "${extracted.value} - ${extracted.description}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    if (state.isRolling) {
        DiceRollOverlay(onGifStarted = state::onGifStarted)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(enabled, lifecycleOwner) {
        val sensorManager =
            currentContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (!enabled || sensorManager == null || accelerometer == null) {
            // still cancel a tap-triggered roll if the app is paused
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                    state.cancel()
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                state.cancel()
            }
        } else {
            var lastShakeTime = 0L
            var listenerRegistered = false
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val x = event.values[0] / SensorManager.GRAVITY_EARTH
                    val y = event.values[1] / SensorManager.GRAVITY_EARTH
                    val z = event.values[2] / SensorManager.GRAVITY_EARTH
                    val gForce = sqrt(x * x + y * y + z * z)
                    if (gForce > SHAKE_G_FORCE_THRESHOLD) {
                        val now = System.currentTimeMillis()
                        if (now - lastShakeTime > SHAKE_DEBOUNCE_MILLIS) {
                            lastShakeTime = now
                            state.roll()
                        }
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }

            fun registerListener() {
                if (!listenerRegistered) {
                    sensorManager.registerListener(
                        listener,
                        accelerometer,
                        SensorManager.SENSOR_DELAY_UI
                    )
                    listenerRegistered = true
                }
            }

            fun unregisterListener() {
                if (listenerRegistered) {
                    sensorManager.unregisterListener(listener)
                    listenerRegistered = false
                }
            }

            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                registerListener()
            }
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> registerListener()
                    Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                        unregisterListener()
                        // cancel any pending roll/toast if the user leaves the app
                        state.cancel()
                    }
                    else -> {}
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                unregisterListener()
                lifecycleOwner.lifecycle.removeObserver(observer)
                state.cancel()
            }
        }
    }
}

@Composable
private fun DiceRollOverlay(onGifStarted: () -> Unit) {
    val context = LocalContext.current
    val imageLoader = remember(context) {
        ImageLoader.Builder(context)
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
    }
    TrackDialogOverlay()
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.25f)),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(R.drawable.dice_roll)
                    .build(),
                imageLoader = imageLoader,
                contentDescription = "Rolling Daygame Dice",
                modifier = Modifier.size(260.dp),
                contentScale = ContentScale.Fit,
                onSuccess = { onGifStarted() }
            )
        }
    }
}

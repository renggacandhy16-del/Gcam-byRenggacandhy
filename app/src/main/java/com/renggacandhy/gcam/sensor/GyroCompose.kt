package com.renggacandhy.gcam.sensor

import android.content.Context
import androidx.compose.runtime.*

@Composable
fun rememberGyroRollAngle(context: Context, isEnabled: Boolean): State<Float> {
    val angle = remember { mutableFloatStateOf(0f) }
    DisposableEffect(context, isEnabled) {
        if (!isEnabled) {
            angle.floatValue = 0f
            onDispose { }
        } else {
            val manager = GyroscopeManager(context.applicationContext)
            manager.onRollChanged = { value -> angle.floatValue = value }
            manager.start()
            onDispose {
                manager.stop()
                manager.onRollChanged = null
            }
        }
    }
    return angle
}

package com.tiagohenriques.project.timermasterlab.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.tiagohenriques.project.timermasterlab.logging.AppLogger

@Composable
fun LiveRaceLifecycle(clockRunning: Boolean, hasEnded: Boolean, busy: Boolean, onLeaveBeforeStart: () -> Unit) {
    val view = LocalView.current
    val context = LocalContext.current
    DisposableEffect(view, clockRunning) {
        val previous = view.keepScreenOn
        if (clockRunning) view.keepScreenOn = true
        onDispose { view.keepScreenOn = previous }
    }

    BackHandler(enabled = !hasEnded) {
        if (!busy) {
            if (!clockRunning) {
                onLeaveBeforeStart()
            } else {
                val activity = context.findActivity()
                if (activity == null || !activity.moveTaskToBack(true)) {
                    AppLogger.e("LiveRaceLifecycle", "Could not move the active race to the background")
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> if (baseContext === this) null else baseContext.findActivity()
    else -> null
}

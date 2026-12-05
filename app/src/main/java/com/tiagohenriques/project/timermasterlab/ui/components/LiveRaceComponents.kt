package com.tiagohenriques.project.timermasterlab.ui.components

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext

@Composable
fun ProvideCompactRaceMetrics(content: @Composable () -> Unit) {
    content()
}

@Composable
fun LiveRaceLifecycle(
    clockRunning: Boolean,
    hasEnded: Boolean,
    busy: Boolean,
    onLeaveBeforeStart: () -> Unit,
) {
    val context = LocalContext.current
    DisposableEffect(clockRunning) {
        val activity = context as? Activity
        if (clockRunning) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

@Composable
fun rememberFinishLineScrollState(started: Set<Any>): LazyListState {
    val listState = rememberLazyListState()
    LaunchedEffect(started) {
        listState.scrollToItem(0)
    }
    return listState
}

@Composable
fun rememberStartQueueScrollState(keys: Set<Any>): LazyListState {
    val listState = rememberLazyListState()
    LaunchedEffect(keys) {
        listState.scrollToItem(0)
    }
    return listState
}

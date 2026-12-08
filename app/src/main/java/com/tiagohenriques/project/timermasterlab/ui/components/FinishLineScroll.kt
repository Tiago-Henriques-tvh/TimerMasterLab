package com.tiagohenriques.project.timermasterlab.ui.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember

@Composable
fun rememberFinishLineScrollState(started: Set<Pair<Long, Long>>): LazyListState {
    return rememberScrollToTopOnAddition(started)
}

@Composable
fun rememberStartQueueScrollState(queuedAthleteIds: Set<Long>): LazyListState {
    return rememberScrollToTopOnAddition(queuedAthleteIds)
}

@Composable
private fun <T> rememberScrollToTopOnAddition(items: Set<T>): LazyListState {
    val listState = rememberLazyListState()
    val previousItems = remember { items.toMutableSet() }
    LaunchedEffect(items) {
        if (items.any { it !in previousItems }) {
            listState.requestScrollToItem(0)
        }
        previousItems.clear()
        previousItems.addAll(items)
    }
    return listState
}

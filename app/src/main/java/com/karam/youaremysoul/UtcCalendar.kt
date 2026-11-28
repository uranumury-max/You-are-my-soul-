package com.karam.youaremysoul

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Date-bound UI refreshes at the next UTC midnight without requiring an app restart. */
internal fun millisUntilNextUtcMidnight(now: Instant): Long {
    val nextMidnight = now.atZone(ZoneOffset.UTC).toLocalDate()
        .plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant()
    return Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1L)
}

@Composable
internal fun rememberUtcToday(): LocalDate {
    var today by remember { mutableStateOf(LocalDate.now(ZoneOffset.UTC)) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(millisUntilNextUtcMidnight(Instant.now()))
            today = LocalDate.now(ZoneOffset.UTC)
        }
    }
    return today
}

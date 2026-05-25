package com.subwaybell.core.common.time

import java.time.Instant

fun interface ClockProvider {
    fun now(): Instant
}

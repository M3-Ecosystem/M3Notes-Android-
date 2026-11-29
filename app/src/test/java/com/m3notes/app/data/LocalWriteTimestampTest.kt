package com.m3notes.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalWriteTimestampTest {
    @Test fun markersAreDistinctAndUseFirestoreMicrosecondPrecision() {
        val markers = List(1000) { nextLocalWriteTimestamp() }
        assertTrue(markers.zipWithNext().all { (a, b) ->
            a.seconds < b.seconds || (a.seconds == b.seconds && a.nanoseconds < b.nanoseconds)
        })
        markers.forEach { assertEquals(0, it.nanoseconds % 1000) }
    }
}

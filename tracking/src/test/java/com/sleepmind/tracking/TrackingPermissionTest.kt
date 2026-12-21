package com.sleepmind.tracking

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackingPermissionTest {
    @Test
    fun `collection outcome represents permission denial gracefully`() {
        val denied = CollectionOutcome(
            events = emptyList(),
            permissionGranted = false,
            note = "Usage Access permission not granted"
        )
        assertFalse(denied.permissionGranted)
        assertTrue(denied.events.isEmpty())
        assertTrue(denied.note.contains("permission"))
    }
}

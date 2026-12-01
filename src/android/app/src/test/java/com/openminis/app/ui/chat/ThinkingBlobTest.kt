package com.openminis.app.ui.chat

import com.openminis.app.ProductionSources
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThinkingBlobTest {
    @Test fun `radii stay inside the bounds for every phase`() {
        var p = 0f
        while (p < 1f) {
            for (r in blobRadii(p)) assertTrue(r in BLOB_MIN_RADIUS..BLOB_MAX_RADIUS)
            p += 0.01f
        }
    }

    @Test fun `shape actually changes over time and is cyclic`() {
        val a = blobRadii(0f).copyOf()
        val b = blobRadii(0.3f).copyOf()
        assertTrue(a.indices.any { kotlin.math.abs(a[it] - b[it]) > 0.05f })
        val c = blobRadii(1f)
        for (i in a.indices) assertEquals(a[i], c[i], 1e-4f)
    }

    @Test fun `points are not all equal so it is a blob not a scaling circle`() {
        val r = blobRadii(0.1f)
        assertTrue(r.max() - r.min() > 0.05f)
    }

    @Test fun `typing indicator uses the blob and keeps label and retry badge`() {
        val src = ProductionSources.read("ui/chat/ChatIndicators.kt")
        assertTrue(src.contains("ThinkingBlob("))
        assertTrue(src.contains("R.string.chat_typing_indicator"))
        assertTrue(src.contains("if (retryAttempt > 0 && onRetryBadgeClick != null) {"))
    }

    @Test fun `blob uses the shared clock, no infinite transition, no gradient`() {
        val src = ProductionSources.read("ui/chat/ThinkingBlob.kt")
        assertTrue(src.contains("rememberDecorativeTick()"))
        assertTrue(!src.contains("InfiniteTransition") && !src.contains("Brush"))
    }
}

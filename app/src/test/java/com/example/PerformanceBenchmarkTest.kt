package com.example

import com.example.domain.clipboard.ContentClassifier
import com.example.domain.clipboard.SensitiveContentDetector
import com.example.domain.model.ClipCollection
import com.example.domain.model.ClipItem
import com.example.domain.model.ClipType
import com.example.domain.quickbubble.QuickBubbleEdge
import com.example.domain.quickbubble.QuickBubbleGeometryEngine
import com.example.domain.quickbubble.QuickBubblePanelSize
import com.example.domain.quickbubble.QuickBubbleSize
import com.example.domain.quickbubble.ScreenSafeBounds
import com.example.domain.quickbubble.WindowLayoutCoalescer
import com.example.domain.tools.SmartTag
import com.example.domain.tools.SpotlightSearchEngine
import com.example.ui.state.ClipVaultUiState
import kotlin.system.measureNanoTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Deterministic pure-JVM micro-benchmarks executable inside Google AI Studio's cloud container.
 *
 * These measure pure Kotlin/JVM CPU throughput and IPC coalescing ratios on realistic ClipVault
 * workloads (1,000 clips, 500 regex classifications, 10,000 overlay frame calculations).
 * They do NOT substitute for physical-device Perfetto frame-pacing or ART TTID/TTFD benchmarks.
 */
class PerformanceBenchmarkTest {

    @Test
    fun `benchmark 1000-clip tagsForClip precomputed O(1) lookup throughput`() {
        val tags = (1..50).map { i ->
            SmartTag(id = "tag_$i", name = "Tag$i", colorArgb = 0xFF006A6A)
        }
        val tagMap = (1L..1000L).associateWith { id ->
            listOf("tag_${((id % 50) + 1)}", "tag_${(((id + 7) % 50) + 1)}")
        }
        val state = ClipVaultUiState(smartTags = tags, clipTagMap = tagMap)

        // Warmup
        repeat(2) {
            for (clipId in 1L..1000L) state.tagsForClip(clipId)
        }

        var totalTags = 0
        val elapsedNs = measureNanoTime {
            repeat(10) {
                for (clipId in 1L..1000L) {
                    totalTags += state.tagsForClip(clipId).size
                }
            }
        }
        val elapsedMs = elapsedNs / 1_000_000.0
        println("BENCHMARK [tagsForClip 10k lookups / 1000 clips]: %.3f ms (total=%d)".format(elapsedMs, totalTags))
        assertEquals(20_000, totalTags)
        assertTrue("10k tag lookups took %.2f ms (limit 2000ms)".format(elapsedMs), elapsedMs < 2_000.0)
    }

    @Test
    fun `benchmark 1000-clip SpotlightSearchEngine fuzzy ranking latency`() {
        val engine = SpotlightSearchEngine()
        val clips = (1L..1000L).map { i ->
            ClipItem(
                id = i,
                title = if (i % 4L == 0L) "Compose Performance Audit #$i" else "Clipboard Note #$i",
                content = when ((i % 5L).toInt()) {
                    0 -> "https://developer.android.com/topic/performance/baselineprofiles/$i"
                    1 -> "fun renderFrame$i() { graphicsLayer { scaleX = 0.98f } }"
                    2 -> "Meeting recap for Q${(i % 4) + 1} sprint planning item $i"
                    3 -> "gradle :app:minifyReleaseWithR8 --stacktrace #$i"
                    else -> "Quick snippet body content with keyword clipvault_perf_$i"
                },
                type = ClipType.entries[(i % 4L).toInt()],
                isPinned = i % 25L == 0L,
                isFavorite = i % 15L == 0L,
                copyCount = (i % 7L).toInt() + 1,
                createdAt = 1_700_000_000_000L + i * 1_000L,
                updatedAt = 1_700_000_000_000L + i * 1_000L,
            )
        }
        val collections = (1L..20L).map { i ->
            ClipCollection(
                id = i,
                name = "Collection $i",
                iconKey = "folder",
                colorArgb = 0xFF006A6A,
                clipCount = 50,
            )
        }
        val queries = listOf("perf", "compose", "baseline", "gradle", "graphicsLayer", "sprint", "clipvault", "audit", "render", "note")

        // Warmup
        engine.search("compose", clips, collections, emptyList())

        var totalMatches = 0
        val elapsedNs = measureNanoTime {
            for (q in queries) {
                totalMatches += engine.search(q, clips, collections, emptyList()).clips.size
            }
        }
        val totalMs = elapsedNs / 1_000_000.0
        val perQueryMs = totalMs / queries.size
        println(
            "BENCHMARK [SpotlightSearchEngine 10 queries x 1000 clips]: total=%.3f ms, avg=%.3f ms/query (matches=%d)"
                .format(totalMs, perQueryMs, totalMatches),
        )
        assertTrue(totalMatches > 0)
        assertTrue("10 Spotlight searches over 1000 clips took %.2f ms (limit 3000ms)".format(totalMs), totalMs < 3_000.0)
    }

    @Test
    fun `benchmark 500-clip ContentClassifier and SensitiveContentDetector batch latency`() {
        val classifier = ContentClassifier()
        val detector = SensitiveContentDetector()
        val corpus = (1..500).map { i ->
            when (i % 6) {
                0 -> "https://example.org/docs/android/perf/$i?ref=clipvault"
                1 -> "engineer$i@example.com"
                2 -> "+1 (415) 555-${1000 + (i % 8999)}"
                3 -> "{\"id\": $i, \"feature\": \"baseline_profile\", \"enabled\": true}"
                4 -> "Your verification code is ${100000 + (i % 899999)} for login"
                else -> "Plain text clipboard entry number $i with normal prose."
            }
        }

        // Warmup
        corpus.take(20).forEach {
            classifier.classify(it)
            detector.assess(it)
        }

        var sensitiveCount = 0
        var codeCount = 0
        val elapsedNs = measureNanoTime {
            for (sample in corpus) {
                if (classifier.classify(sample) == ClipType.CODE) codeCount++
                if (detector.assess(sample).isSensitive) sensitiveCount++
            }
        }
        val totalMs = elapsedNs / 1_000_000.0
        val perClipUs = (elapsedNs / 1_000.0) / corpus.size
        println(
            "BENCHMARK [Classifier+Sensitive 500 clips]: total=%.3f ms, avg=%.2f us/clip (code=%d, sensitive=%d)"
                .format(totalMs, perClipUs, codeCount, sensitiveCount),
        )
        assertTrue(codeCount > 50)
        assertTrue(sensitiveCount > 50)
        assertTrue("500-clip classification took %.2f ms (limit 3000ms)".format(totalMs), totalMs < 3_000.0)
    }

    @Test
    fun `benchmark 10000-event WindowLayoutCoalescer IPC reduction and QuickBubbleGeometryEngine frame math`() {
        val phone = ScreenSafeBounds(
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            insetTopPx = 108,
            insetBottomPx = 144,
            density = 3f,
        )
        var ipcCommits = 0
        var lastX = 0
        var lastY = 0
        val coalescer = WindowLayoutCoalescer(
            scheduleFrameCallback = {},
            cancelFrameCallback = {},
            commitPosition = { x, y ->
                ipcCommits++
                lastX = x
                lastY = y
            },
        )

        // Warmup
        repeat(100) {
            QuickBubbleGeometryEngine.computeCollapsedBubbleRect(
                edge = QuickBubbleEdge.RIGHT,
                verticalFraction = 0.5f,
                bubbleDiameterDp = QuickBubbleSize.STANDARD.diameterDp,
                bounds = phone,
            )
        }

        var rectChecksum = 0L
        val elapsedNs = measureNanoTime {
            // Simulate 1,000 display VSYNC frames with 10 raw 240Hz touch events per frame (10,000 events)
            for (frame in 0 until 1_000) {
                for (subSample in 0 until 10) {
                    coalescer.enqueue(xPx = (frame + subSample) % 900, yPx = 200 + ((frame * 10 + subSample) % 1600))
                }
                coalescer.onFrameTick()

                val fraction = 0.1f + ((frame % 80) / 100f)
                val edge = if (frame % 2 == 0) QuickBubbleEdge.RIGHT else QuickBubbleEdge.LEFT
                val collapsed = QuickBubbleGeometryEngine.computeCollapsedBubbleRect(
                    edge = edge,
                    verticalFraction = fraction,
                    bubbleDiameterDp = QuickBubbleSize.STANDARD.diameterDp,
                    bounds = phone,
                )
                val expanded = QuickBubbleGeometryEngine.computeExpandedWorkspaceGeometry(
                    edge = edge,
                    verticalFraction = fraction,
                    panelSize = QuickBubblePanelSize.STANDARD,
                    bubbleSize = QuickBubbleSize.STANDARD,
                    bounds = phone,
                )
                rectChecksum += collapsed.xPx + expanded.windowRect.yPx
            }
        }
        val elapsedMs = elapsedNs / 1_000_000.0
        val ipcReductionPct = ((10_000 - ipcCommits) * 100.0) / 10_000.0
        println(
            "BENCHMARK [10k touch samples -> %d IPC commits (%.1f%% reduction) + 2k geometry solves]: %.3f ms (last=%d,%d, chk=%d)"
                .format(ipcCommits, ipcReductionPct, elapsedMs, lastX, lastY, rectChecksum),
        )
        assertEquals(1_000, ipcCommits)
        assertTrue(rectChecksum != 0L)
        assertTrue("Overlay coalescing + geometry benchmark took %.2f ms (limit 2000ms)".format(elapsedMs), elapsedMs < 2_000.0)
    }
}

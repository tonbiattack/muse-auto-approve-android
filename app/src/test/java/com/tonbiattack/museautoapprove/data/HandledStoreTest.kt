package com.tonbiattack.museautoapprove.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HandledStoreTest {

    private val now = 1_800_000_000_000L

    @Test
    fun prune_keeps_recent_entries_only() {
        val entries = mapOf(
            "old" to now - HandledStore.TTL_MS - 1,
            "fresh" to now - 1_000,
        )
        val pruned = HandledStore.prune(entries, now)
        assertEquals(setOf("fresh"), pruned.keys)
    }

    @Test
    fun prune_drops_entries_from_the_future() {
        val pruned = HandledStore.prune(mapOf("clock-skew" to now + 60_000), now)
        assertTrue(pruned.isEmpty())
    }

    @Test
    fun prune_keeps_the_newest_entries_when_over_the_cap() {
        val entries = (0 until HandledStore.MAX_ENTRIES + 20)
            .associate { "key-$it" to now - it * 1_000L }
        val pruned = HandledStore.prune(entries, now)
        assertEquals(HandledStore.MAX_ENTRIES, pruned.size)
        assertTrue(pruned.containsKey("key-0"))
        assertTrue(!pruned.containsKey("key-${HandledStore.MAX_ENTRIES + 19}"))
    }
}

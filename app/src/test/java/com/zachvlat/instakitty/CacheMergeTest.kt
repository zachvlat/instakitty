package com.zachvlat.instakitty

import com.zachvlat.instakitty.data.local.CachedUserPosts
import com.zachvlat.instakitty.data.local.mergeUserPostsCache
import org.junit.Assert.assertEquals
import org.junit.Test

class CacheMergeTest {

    private fun entry(fetchedAt: Long) = CachedUserPosts(fetchedAt, emptyList())

    @Test
    fun mergesNewAndKeepsExisting() {
        val merged = mergeUserPostsCache(
            existing = mapOf("a" to entry(1)),
            followed = listOf("a", "b"),
            fetched = mapOf("b" to entry(2))
        )
        assertEquals(setOf("a", "b"), merged.keys)
        assertEquals(1L, merged["a"]?.fetchedAt)
        assertEquals(2L, merged["b"]?.fetchedAt)
    }

    @Test
    fun prunesUnfollowedUsers() {
        val merged = mergeUserPostsCache(
            existing = mapOf("a" to entry(1), "gone" to entry(2)),
            followed = listOf("a"),
            fetched = emptyMap()
        )
        assertEquals(setOf("a"), merged.keys)
    }

    @Test
    fun isCaseInsensitiveOnUsernames() {
        val merged = mergeUserPostsCache(
            existing = mapOf("nasa" to entry(1)),
            followed = listOf("NASA"),
            fetched = emptyMap()
        )
        assertEquals(setOf("nasa"), merged.keys)
    }
}

package com.zachvlat.instakitty.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zachvlat.instakitty.data.remote.Post
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Serializable
data class CachedUserPosts(
    val fetchedAt: Long,
    val posts: List<Post>
)

class SettingsDataStore(private val context: Context) {

    companion object {
        private val INSTANCE_URL = stringPreferencesKey("instance_url")
        private val API_TOKEN = stringPreferencesKey("api_token")
        private val FOLLOWED_USERS = stringPreferencesKey("followed_users")
        private val PROFILE_PICS = stringPreferencesKey("profile_pics")
        private val FAVORITE_QUERIES = stringPreferencesKey("favorite_queries")
        private val SAVED_POSTS = stringPreferencesKey("saved_posts")
        private val SAVED_POSTS_CACHE = stringPreferencesKey("saved_posts_cache")
        private val USER_POSTS_CACHE = stringPreferencesKey("user_posts_cache")
    }

    val instanceUrl: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[INSTANCE_URL] ?: ""
    }

    val apiToken: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[API_TOKEN] ?: ""
    }

    val isConfigured: Flow<Boolean> = context.dataStore.data.map { prefs ->
        !prefs[INSTANCE_URL].isNullOrBlank()
    }

    val followedUsers: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[FOLLOWED_USERS] ?: return@map emptySet()
        try {
            Json.decodeFromString<Set<String>>(raw)
        } catch (_: Exception) {
            emptySet()
        }
    }

    val profilePics: Flow<Map<String, String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[PROFILE_PICS] ?: return@map emptyMap()
        try {
            Json.decodeFromString<Map<String, String>>(raw)
        } catch (_: Exception) {
            emptyMap()
        }
    }

    val favoriteQueries: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[FAVORITE_QUERIES] ?: return@map emptyList()
        try {
            Json.decodeFromString<List<String>>(raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    val savedPosts: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[SAVED_POSTS] ?: return@map emptySet()
        try {
            Json.decodeFromString<Set<String>>(raw)
        } catch (_: Exception) {
            emptySet()
        }
    }

    suspend fun getSavedPostsSnapshot(): Set<String> = savedPosts.first()

    /** Full metadata for saved posts, so the Saved tab and exports do not refetch them. */
    suspend fun getSavedPostsCacheSnapshot(): Map<String, Post> {
        val raw = context.dataStore.data.first()[SAVED_POSTS_CACHE] ?: return emptyMap()
        return try {
            Json.decodeFromString<Map<String, Post>>(raw)
        } catch (_: Exception) {
            emptyMap()
        }
    }

    /** Adds to the cache without replacing entries written since the caller's snapshot. */
    suspend fun mergeSavedPostsCache(fetched: Map<String, Post>) {
        if (fetched.isEmpty()) return
        context.dataStore.edit { prefs ->
            val cached = decodePostCache(prefs[SAVED_POSTS_CACHE])
            cached.putAll(fetched)
            prefs[SAVED_POSTS_CACHE] = Json.encodeToString(cached)
        }
    }

    suspend fun cacheSavedPost(post: Post) {
        val shortcode = post.shortcode ?: return
        context.dataStore.edit { prefs ->
            val cached = decodePostCache(prefs[SAVED_POSTS_CACHE])
            cached[shortcode] = post
            prefs[SAVED_POSTS_CACHE] = Json.encodeToString(cached)
        }
    }

    suspend fun addSavedPosts(shortcodes: Collection<String>) {
        if (shortcodes.isEmpty()) return
        context.dataStore.edit { prefs ->
            val raw = prefs[SAVED_POSTS] ?: "[]"
            val current = try {
                Json.decodeFromString<MutableSet<String>>(raw)
            } catch (_: Exception) {
                mutableSetOf()
            }
            current.addAll(shortcodes)
            prefs[SAVED_POSTS] = Json.encodeToString(current)
        }
    }

    private fun decodePostCache(raw: String?): MutableMap<String, Post> {
        if (raw == null) return mutableMapOf()
        return try {
            Json.decodeFromString<MutableMap<String, Post>>(raw)
        } catch (_: Exception) {
            mutableMapOf()
        }
    }

    private fun decodeUserPostsCache(raw: String?): Map<String, CachedUserPosts> {
        if (raw == null) return emptyMap()
        return try {
            Json.decodeFromString<Map<String, CachedUserPosts>>(raw)
        } catch (_: Exception) {
            emptyMap()
        }
    }

    suspend fun getUserPostsCacheSnapshot(): Map<String, CachedUserPosts> {
        val raw = context.dataStore.data.first()[USER_POSTS_CACHE] ?: return emptyMap()
        return try {
            Json.decodeFromString<Map<String, CachedUserPosts>>(raw)
        } catch (_: Exception) {
            emptyMap()
        }
    }

    suspend fun saveUserPostsCache(
        fetched: Map<String, CachedUserPosts>,
        followed: Collection<String>
    ) {
        context.dataStore.edit { prefs ->
            val existing = decodeUserPostsCache(prefs[USER_POSTS_CACHE])
            prefs[USER_POSTS_CACHE] = Json.encodeToString(
                mergeUserPostsCache(existing, followed, fetched)
            )
        }
    }

    suspend fun toggleSavePost(shortcode: String, post: Post? = null) {
        context.dataStore.edit { prefs ->
            val raw = prefs[SAVED_POSTS] ?: "[]"
            val current = try {
                Json.decodeFromString<MutableSet<String>>(raw)
            } catch (_: Exception) {
                mutableSetOf()
            }
            if (shortcode in current) {
                current.remove(shortcode)
                val cached = decodePostCache(prefs[SAVED_POSTS_CACHE])
                if (cached.remove(shortcode) != null) {
                    prefs[SAVED_POSTS_CACHE] = Json.encodeToString(cached)
                }
            } else {
                current.add(shortcode)
                if (post != null && post.shortcode == shortcode) {
                    val cached = decodePostCache(prefs[SAVED_POSTS_CACHE])
                    cached[shortcode] = post
                    prefs[SAVED_POSTS_CACHE] = Json.encodeToString(cached)
                }
            }
            prefs[SAVED_POSTS] = Json.encodeToString(current)
        }
    }

    suspend fun getProfilePicsSnapshot(): Map<String, String> = profilePics.first()

    suspend fun saveInstance(url: String, token: String = "") {
        val normalized = url.trimEnd('/')
        var changed = false
        context.dataStore.edit { prefs ->
            val previous = prefs[INSTANCE_URL]
            if (!previous.isNullOrBlank() && previous != normalized) {
                changed = true
                prefs.remove(FOLLOWED_USERS)
                prefs.remove(PROFILE_PICS)
                prefs.remove(FAVORITE_QUERIES)
                prefs.remove(SAVED_POSTS)
                prefs.remove(SAVED_POSTS_CACHE)
                prefs.remove(USER_POSTS_CACHE)
            }
            prefs[INSTANCE_URL] = normalized
            prefs[API_TOKEN] = token.trim()
        }
        if (changed) AvatarCache.clear(context)
    }

    suspend fun toggleFollow(username: String) {
        context.dataStore.edit { prefs ->
            val raw = prefs[FOLLOWED_USERS] ?: "[]"
            val current = try {
                Json.decodeFromString<MutableSet<String>>(raw)
            } catch (_: Exception) {
                mutableSetOf()
            }
            if (username in current) {
                current.remove(username)
                val picsRaw = prefs[PROFILE_PICS] ?: "{}"
                val pics = try {
                    Json.decodeFromString<MutableMap<String, String>>(picsRaw)
                } catch (_: Exception) {
                    mutableMapOf()
                }
                pics.remove(username)
                prefs[PROFILE_PICS] = Json.encodeToString(pics)
                AvatarCache.fileFor(context, username).delete()
            } else {
                current.add(username)
            }
            prefs[FOLLOWED_USERS] = Json.encodeToString(current)
        }
    }

    suspend fun addFollowedUsers(usernames: Collection<String>) {
        context.dataStore.edit { prefs ->
            val raw = prefs[FOLLOWED_USERS] ?: "[]"
            val current = try {
                Json.decodeFromString<MutableSet<String>>(raw)
            } catch (_: Exception) {
                mutableSetOf()
            }
            current.addAll(usernames)
            prefs[FOLLOWED_USERS] = Json.encodeToString(current)
        }
    }

    suspend fun saveProfilePics(pics: Map<String, String>) {
        context.dataStore.edit { prefs ->
            prefs[PROFILE_PICS] = Json.encodeToString(pics)
        }
    }

    suspend fun updateProfilePic(username: String, url: String) {
        context.dataStore.edit { prefs ->
            val raw = prefs[PROFILE_PICS] ?: "{}"
            val current = try {
                Json.decodeFromString<MutableMap<String, String>>(raw)
            } catch (_: Exception) {
                mutableMapOf()
            }
            current[username] = url
            prefs[PROFILE_PICS] = Json.encodeToString(current)
        }
    }

    suspend fun toggleFavoriteQuery(query: String) {
        context.dataStore.edit { prefs ->
            val raw = prefs[FAVORITE_QUERIES] ?: "[]"
            val current = try {
                Json.decodeFromString<MutableList<String>>(raw)
            } catch (_: Exception) {
                mutableListOf()
            }
            if (query in current) {
                current.remove(query)
            } else {
                current.add(query)
            }
            prefs[FAVORITE_QUERIES] = Json.encodeToString(current)
        }
    }

}

internal fun mergeUserPostsCache(
    existing: Map<String, CachedUserPosts>,
    followed: Collection<String>,
    fetched: Map<String, CachedUserPosts>
): Map<String, CachedUserPosts> {
    val allowed = followed.map { it.lowercase() }.toSet()
    return (existing + fetched).filterKeys { it in allowed }
}

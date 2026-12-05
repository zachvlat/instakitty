package com.zachvlat.instakitty.ui.user

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.zachvlat.instakitty.data.remote.Post
import com.zachvlat.instakitty.util.formatCount
import com.zachvlat.instakitty.ui.components.RichText

private const val SIBLING_WINDOW = 4

@Composable
fun UserScreen(
    username: String,
    onBack: () -> Unit,
    onPostClick: (String, List<String>) -> Unit,
    onUserClick: (String) -> Unit,
    onHashtagClick: (String) -> Unit,
    viewModel: UserViewModel = viewModel()
) {
    LaunchedEffect(username) {
        viewModel.loadUser(username)
    }

    val state by viewModel.state.collectAsState()
    val gridState = rememberLazyGridState()

    LaunchedEffect(gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index) {
        val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: return@LaunchedEffect
        if (lastVisible >= state.posts.size - 6 && state.endCursor != null && !state.isLoadingMore) {
            viewModel.loadMore()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(Modifier.weight(1f))
            Text(
                text = state.user?.username ?: username,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.weight(1f))
        }

        Box(modifier = Modifier.fillMaxSize()) {
            when {
                state.isLoading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                state.error != null -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = state.error ?: "",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { viewModel.loadUser(username) }) {
                            Text("Retry")
                        }
                    }
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        state = gridState,
                        contentPadding = PaddingValues(0.dp),
                        horizontalArrangement = Arrangement.spacedBy(1.dp),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        item(span = { GridItemSpan(3) }) {
                            state.user?.let { user ->
                                UserHeader(
                                    user = user,
                                    isFollowing = state.isFollowing,
                                    onToggleFollow = { viewModel.toggleFollow() },
                                    onUserClick = onUserClick,
                                    onHashtagClick = onHashtagClick
                                )
                            }
                        }
                        item(span = { GridItemSpan(3) }) {
                            if (state.posts.isNotEmpty()) {
                                HorizontalDivider()
                            }
                        }
                        val posts = state.posts
                        items(posts.size, key = { index -> "${posts[index].shortcode ?: posts[index].id ?: "post"}_$index" }) { index ->
                            val post = posts[index]
                            ProfilePostThumbnail(
                                post = post,
                                onClick = {
                                    val shortcode = post.shortcode ?: return@ProfilePostThumbnail
                                    val clicked = posts.indexOfFirst { it.shortcode == shortcode }
                                    val from = (clicked - SIBLING_WINDOW).coerceAtLeast(0)
                                    val to = (clicked + SIBLING_WINDOW + 1).coerceAtMost(posts.size)
                                    onPostClick(
                                        shortcode,
                                        posts.subList(from, to).mapNotNull { it.shortcode }
                                    )
                                }
                            )
                        }
                        if (state.isLoadingMore) {
                            item(span = { GridItemSpan(3) }) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UserHeader(
    user: com.zachvlat.instakitty.data.remote.User,
    isFollowing: Boolean,
    onToggleFollow: () -> Unit,
    onUserClick: (String) -> Unit,
    onHashtagClick: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val pp = user.profilePicture ?: user.profilePicUrl
            Box(
                modifier = Modifier.size(88.dp),
                contentAlignment = Alignment.Center
            ) {
                if (pp != null) {
                    AsyncImage(
                        model = pp,
                        contentDescription = null,
                        modifier = Modifier
                            .size(74.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Surface(
                        modifier = Modifier.size(74.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {}
                }
            }
            Spacer(Modifier.width(16.dp))
            val mediaCount = user.mediaCount
            val followerCount = user.followerCount
            val followingCount = user.followingCount
            if (mediaCount != null || followerCount != null || followingCount != null) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    mediaCount?.let { StatItem("Posts", it) }
                    followerCount?.let { StatItem("Followers", it) }
                    followingCount?.let { StatItem("Following", it) }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = user.displayName ?: user.username ?: "",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
        if (user.username != null && !user.biography.isNullOrBlank()) {
            RichText(
                text = user.biography,
                fontSize = 14.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                onHashtagClick = onHashtagClick,
                onUserClick = onUserClick
            )
        }

        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onToggleFollow,
            modifier = Modifier.fillMaxWidth(),
            colors = if (isFollowing) {
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                ButtonDefaults.buttonColors()
            }
        ) {
            Text(if (isFollowing) "Following" else "Follow")
        }

        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun StatItem(label: String, count: Int) {    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = formatCount(count.toLong()),
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp
        )
        Text(
            text = label,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ProfilePostThumbnail(
    post: Post,
    onClick: () -> Unit
) {
    val mediaUrl = post.imageUrl ?: post.images?.firstOrNull()?.imageUrl
        ?: post.videoThumbnail ?: post.thumbnail

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clickable(onClick = onClick)
    ) {
        if (mediaUrl != null) {
            AsyncImage(
                model = mediaUrl,
                contentDescription = post.altText ?: "Post thumbnail",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("?", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (post.videoUrl != null || post.kind == "reel") {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(24.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Video",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}


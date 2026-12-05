package com.zachvlat.instakitty.ui.saved

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zachvlat.instakitty.ui.components.PostCard

@Composable
fun SavedScreen(
    onOpenPost: (String) -> Unit,
    onOpenUser: (String) -> Unit,
    onHashtagClick: (String) -> Unit,
    viewModel: SavedViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    val removing by viewModel.removing.collectAsState()
    val visiblePosts = state.posts.filter { it.shortcode !in removing }
    val failed = state.failedShortcodes.filter { it !in removing }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Saved",
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 16.dp),
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Start
        )

        Box(modifier = Modifier.fillMaxSize()) {
            when {
                state.isLoading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                visiblePosts.isEmpty() && failed.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "No saved posts yet.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Tap the bookmark on a post to save it here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(visiblePosts, key = { it.shortcode ?: it.id ?: it.hashCode() }) { post ->
                            PostCard(
                                post = post,
                                onPostClick = onOpenPost,
                                onUserClick = onOpenUser,
                                onHashtagClick = onHashtagClick,
                                onDelete = { post.shortcode?.let(viewModel::removeSaved) }
                            )
                        }
                        items(failed, key = { "failed_$it" }) { shortcode ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Could not load this saved post",
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                        Text(
                                            text = shortcode,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { viewModel.removeSaved(shortcode) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Remove")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
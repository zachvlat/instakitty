package com.zachvlat.instakitty.ui.explore

import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.zachvlat.instakitty.data.remote.ExploreItem
import com.zachvlat.instakitty.data.remote.PopularEntry
import com.zachvlat.instakitty.data.remote.PopularSection
import com.zachvlat.instakitty.data.remote.User
import com.zachvlat.instakitty.util.InstagramLinkParser
import com.zachvlat.instakitty.util.formatCount

@Composable
fun ExploreScreen(
    onPostClick: (String) -> Unit,
    onUserClick: (String) -> Unit,
    initialQuery: String = "",
    viewModel: ExploreViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    val gridState = rememberLazyGridState()
    var webQuery by remember { mutableStateOf<String?>(null) }

    // A hashtag opened from elsewhere arrives as a route argument and is searched immediately.
    LaunchedEffect(initialQuery) {
        if (initialQuery.isNotBlank()) viewModel.searchTopic(initialQuery)
    }

    // Back closes the embedded web search first, then leaves an open topic.
    BackHandler(
        enabled = webQuery != null ||
            (state.searchMode == SearchMode.Hashtags && state.currentTopic != null)
    ) {
        if (webQuery != null) webQuery = null else viewModel.backToPopular()
    }

    LaunchedEffect(gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index) {
        val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: return@LaunchedEffect
        if (lastVisible >= state.items.size - 6 && state.endCursor != null && !state.isLoadingMore) {
            viewModel.loadMore()
        }
    }

    // Accounts mode accepts pasted post/profile links and plain usernames, opening the top
    // match (or the typed name) directly; hashtags mode searches the topic.
    val onSubmit: () -> Unit = submit@{
        webQuery = null
        if (state.searchMode == SearchMode.Hashtags) {
            viewModel.search()
            return@submit
        }
        val query = state.searchQuery.trim()
        val route = InstagramLinkParser.routeFromUrl(query)
        when {
            route != null && route.startsWith("post/") -> onPostClick(route.removePrefix("post/"))
            route != null && route.startsWith("user/") -> onUserClick(route.removePrefix("user/"))
            state.userResults.isNotEmpty() -> state.userResults.first().username?.let(onUserClick)
            else -> query.removePrefix("@").trim('/').ifBlank { null }?.let(onUserClick)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Explore",
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 16.dp),
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Start
        )

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = {
                    webQuery = null
                    viewModel.onSearchQueryChange(it)
                },
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text(
                        if (state.searchMode == SearchMode.Hashtags) "Search a hashtag..."
                        else "Username or Instagram link..."
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear")
                        }
                    }
                }
            )
            Spacer(Modifier.width(8.dp))
            FilledIconButton(onClick = { onSubmit() }) {
                Icon(Icons.Filled.Search, contentDescription = "Search")
            }
        }

        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            SearchMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = state.searchMode == mode,
                    onClick = {
                        webQuery = null
                        viewModel.onSearchModeChange(mode)
                    },
                    shape = SegmentedButtonDefaults.itemShape(index, SearchMode.entries.size),
                    icon = {},
                    label = { Text(mode.name) }
                )
            }
        }

        if (state.searchMode == SearchMode.Accounts) {
            val activeWebQuery = webQuery
            if (activeWebQuery != null) {
                WebSearchView(
                    query = activeWebQuery,
                    onPostClick = onPostClick,
                    onUserClick = onUserClick,
                    onDismiss = { webQuery = null }
                )
            } else {
                UserResults(
                    query = state.searchQuery,
                    isSearching = state.isSearchingUsers,
                    error = state.userSearchError,
                    results = state.userResults,
                    onUserClick = onUserClick,
                    onSearchWeb = { webQuery = it }
                )
            }
            return@Column
        }

        val currentTopic = state.currentTopic
        if (currentTopic != null && currentTopic !in state.favoriteQueries) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "#$currentTopic",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { viewModel.toggleFavorite() }) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = if (viewModel.isFavorited(currentTopic)) "Unfavorite" else "Favorite",
                        tint = if (viewModel.isFavorited(currentTopic))
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    )
                }
            }
        }

        if (state.favoriteQueries.isNotEmpty()) {
            val chipState = rememberLazyListState()
            LazyRow(
                state = chipState,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.favoriteQueries, key = { it }) { query ->
                    InputChip(
                        selected = query == state.currentTopic,
                        onClick = { viewModel.searchTopic(query) },
                        label = { Text("#$query") },
                        trailingIcon = {
                            IconButton(
                                onClick = { viewModel.removeFavorite(query) },
                                modifier = Modifier.size(18.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Remove",
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        Box(modifier = Modifier.fillMaxSize()) {
            when {
                state.isLoading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                state.error != null -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = state.error ?: "",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { state.currentTopic?.let { viewModel.searchTopic(it) } }) {
                            Text("Retry")
                        }
                    }
                }
                state.currentTopic != null && state.items.isEmpty() && !state.isLoading -> {
                    Text(
                        text = "No results for \"${state.currentTopic}\"",
                        modifier = Modifier.align(Alignment.Center),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                state.currentTopic == null -> {
                    PopularTopics(
                        sections = state.popularSections,
                        isLoading = state.isLoadingPopular,
                        error = state.popularError,
                        onTopicClick = viewModel::searchTopic,
                        onRetry = viewModel::loadPopular
                    )
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        state = gridState,
                        contentPadding = PaddingValues(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(state.items.size, key = { index -> "${state.items[index].shortcode}_$index" }) { index ->
                            val item = state.items[index]
                            ExploreThumbnail(
                                item = item,
                                onClick = { item.shortcode?.let(onPostClick) }
                            )
                        }
                        if (state.isLoadingMore) {
                            item(span = { GridItemSpan(3) }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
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
private fun UserResults(
    query: String,
    isSearching: Boolean,
    error: String?,
    results: List<User>,
    onUserClick: (String) -> Unit,
    onSearchWeb: (String) -> Unit
) {
    val normalized = query.trim().removePrefix("@")
    Box(modifier = Modifier.fillMaxSize()) {
        when {
            isSearching -> {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
            results.isNotEmpty() -> {
                LazyColumn(contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) {
                    items(results, key = { it.username ?: it.id ?: it.hashCode() }) { user ->
                        UserResultItem(
                            user = user,
                            onClick = { user.username?.let(onUserClick) }
                        )
                    }
                    if (normalized.isNotBlank()) {
                        item {
                            SearchWebRow(
                                query = normalized,
                                onClick = { onSearchWeb(normalized) }
                            )
                        }
                    }
                }
            }
            else -> {
                val canSearchWeb = normalized.length >= 3
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = when {
                            error != null -> error
                            normalized.length < 3 -> "Type at least 3 characters to search accounts"
                            else -> "No users found"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    if (canSearchWeb) {
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(onClick = { onSearchWeb(normalized) }) {
                            Text("Search for more")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchWebRow(
    query: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Search, contentDescription = null)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = "Search for more",
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "Search the web for \"$query\"",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun UserResultItem(
    user: User,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val pp = user.profilePicture ?: user.profilePicUrl
        if (pp != null) {
            AsyncImage(
                model = pp,
                contentDescription = null,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop
            )
        } else {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = user.username?.firstOrNull()?.uppercase() ?: "?",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = user.username ?: "unknown",
                fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.bodyMedium
            )
            if (!user.displayName.isNullOrBlank()) {
                Text(
                    text = user.displayName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ExploreThumbnail(
    item: ExploreItem,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clickable(onClick = onClick)
    ) {
        if (item.thumbnail != null) {
            AsyncImage(
                model = item.thumbnail,
                contentDescription = item.caption ?: "Explore post",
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
        if (item.videoUrl != null) {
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
        if (item.playCount != null && item.playCount > 0) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(4.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
            ) {
                Text(
                    text = formatCount(item.playCount),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun PopularTopics(
    sections: List<PopularSection>,
    isLoading: Boolean,
    error: String?,
    onTopicClick: (String) -> Unit,
    onRetry: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        when {
            isLoading && sections.isEmpty() -> {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
            sections.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = error ?: "Search for a topic to explore",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    if (error != null) {
                        Spacer(Modifier.height(12.dp))
                        TextButton(onClick = onRetry) { Text("Retry") }
                    }
                }
            }
            else -> {
                LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                    items(sections.size) { index ->
                        val section = sections[index]
                        if (!section.title.isNullOrBlank()) {
                            Text(
                                text = section.title,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(section.entries.size) { i ->
                                val entry = section.entries[i]
                                PopularTopicCard(
                                    entry = entry,
                                    onClick = { entry.text?.let(onTopicClick) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PopularTopicCard(entry: PopularEntry, onClick: () -> Unit) {
    val text = entry.text ?: return
    Box(
        modifier = Modifier
            .size(width = 120.dp, height = 170.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        if (entry.thumbnail != null) {
            AsyncImage(
                model = entry.thumbnail,
                contentDescription = text,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {}
        }
        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
        ) {
            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                Text(
                    text = "#$text",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                entry.count?.let {
                    Text(
                        text = "${formatCount(it)} posts",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun WebSearchView(
    query: String,
    onPostClick: (String) -> Unit,
    onUserClick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val dismiss = rememberUpdatedState(onDismiss)
    val openPost = rememberUpdatedState(onPostClick)
    val openUser = rememberUpdatedState(onUserClick)
    val url = remember(query) {
        "https://html.duckduckgo.com/html/?q=" +
            android.net.Uri.encode("site:instagram.com $query")
    }
    val webView = remember {
        WebView(context).apply {
            settings.javaScriptEnabled = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val route = InstagramLinkParser.routeFromWebUrl(
                        request?.url?.toString()
                    ) ?: return false
                    dismiss.value()
                    if (route.startsWith("post/")) {
                        openPost.value(route.removePrefix("post/"))
                    } else {
                        openUser.value(route.removePrefix("user/"))
                    }
                    return true
                }
            }
            loadUrl(url)
        }
    }
    DisposableEffect(Unit) {
        onDispose { webView.destroy() }
    }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Search on Instagram",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = "Close")
            }
        }
        AndroidView(
            factory = { webView },
            modifier = Modifier.fillMaxSize()
        )
    }
}


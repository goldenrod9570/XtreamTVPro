package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.FavoriteChannel
import com.example.data.model.Playlist
import com.example.data.model.XtreamCategory
import com.example.data.model.XtreamStream
import com.example.ui.theme.FavoriteGold
import com.example.ui.viewmodel.IptvViewModel
import com.example.ui.viewmodel.Screen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: IptvViewModel,
    onNavigateBack: () -> Unit
) {
    val playlist by viewModel.selectedPlaylist.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val allStreams by viewModel.allStreams.collectAsState()
    val selectedType by viewModel.selectedType.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()

    val isDark by viewModel.isDarkTheme.collectAsState()

    // Filter streams based on search query
    val filteredStreams = remember(allStreams, searchQuery) {
        if (searchQuery.isBlank()) {
            allStreams
        } else {
            allStreams.filter { it.name.contains(searchQuery, ignoreCase = true) }
        }
    }

    Scaffold(
        topBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
                CenterAlignedTopAppBar(
                    title = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "STREAM",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = (-1.5).sp,
                                        fontSize = 24.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "XT",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = (-1.5).sp,
                                        fontSize = 24.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = (playlist?.name ?: "IPTV Oynatıcı").uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("exit_playlist_button")) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                contentDescription = "Abonelik Değiştir",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { viewModel.setTheme(if (isDark == true) false else true) },
                            modifier = Modifier.testTag("theme_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (isDark == true) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "Tema Ayarla",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )

                // High Fidelity Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.updateSearchQuery(it) },
                    placeholder = { Text("Kanal, dizi veya film ara...", fontSize = 14.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                Icon(Icons.Default.Clear, contentDescription = "Temizle")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("search_bar_input"),
                    shape = RoundedCornerShape(26.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.15f),
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    singleLine = true
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            // Elegant Navigation Mode Tabs Row
            MainMediaTabs(
                selectedType = selectedType,
                onSelectType = { viewModel.setType(it) }
            )

            if (selectedType != "favorites") {
                // Category Chips Horizontal Scroll view for tidy organization
                CategoryScroller(
                    categories = categories,
                    selectedCategory = selectedCategory,
                    onSelectCategory = { viewModel.setCategory(it) }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else {
                if (selectedType == "favorites") {
                    if (favorites.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Default.StarBorder,
                            message = "Favori listeniz henüz boş.\nİçeriklerin yanındaki yıldıza dokunarak favorilerinizi hemen kaydedebilirsiniz!"
                        )
                    } else {
                        // Filter favorites based on query
                        val filteredFavs = remember(favorites, searchQuery) {
                            if (searchQuery.isBlank()) favorites
                            else favorites.filter { it.name.contains(searchQuery, ignoreCase = true) }
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(150.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .weight(1f)
                                .padding(horizontal = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(filteredFavs) { favorite ->
                                FavoriteChannelCard(
                                    favorite = favorite,
                                    onPlay = {
                                        // Construct adaptive stream structure
                                        val adapted = XtreamStream(
                                            num = 1,
                                            name = favorite.name,
                                            streamId = favorite.streamId,
                                            streamIcon = favorite.iconUrl,
                                            categoryId = favorite.categoryId
                                        )
                                        viewModel.playStream(adapted)
                                    },
                                    onRemove = {
                                        // Construct adaptive stream
                                        val adapted = XtreamStream(
                                            num = 1,
                                            name = favorite.name,
                                            streamId = favorite.streamId,
                                            streamIcon = favorite.iconUrl,
                                            categoryId = favorite.categoryId
                                        )
                                        viewModel.toggleFavorite(adapted)
                                    }
                                )
                            }
                        }
                    }
                } else {
                    if (filteredStreams.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Default.TvOff,
                            message = "Bu kategori içinde gösterilecek uygun yayın bulunamadı."
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(150.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .weight(1f)
                                .padding(horizontal = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(filteredStreams) { stream ->
                                val idSuffix = stream.streamId ?: ""
                                val isFav = favorites.any { it.streamId == idSuffix }
                                ChannelCard(
                                    stream = stream,
                                    isFavorite = isFav,
                                    type = selectedType,
                                    onPlay = { viewModel.playStream(stream) },
                                    onToggleFavorite = { viewModel.toggleFavorite(stream) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MainMediaTabs(
    selectedType: String,
    onSelectType: (String) -> Unit
) {
    val tabs = listOf(
        Triple("live", "Canlı TV", Icons.Default.Tv),
        Triple("movie", "Filmler", Icons.Default.Movie),
        Triple("series", "Diziler", Icons.Default.VideoLibrary),
        Triple("favorites", "Favoriler", Icons.Default.Star)
    )

    ScrollableTabRow(
        selectedTabIndex = tabs.indexOfFirst { it.first == selectedType }.coerceAtLeast(0),
        edgePadding = 12.dp,
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.primary,
        divider = {},
        indicator = { tabPositions ->
            val index = tabs.indexOfFirst { it.first == selectedType }.coerceAtLeast(0)
            if (index < tabPositions.size) {
                TabRowDefaults.Indicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[index]),
                    color = MaterialTheme.colorScheme.primary,
                    height = 3.dp
                )
            }
        }
    ) {
        tabs.forEach { tab ->
            val active = selectedType == tab.first
            Tab(
                selected = active,
                onClick = { onSelectType(tab.first) },
                icon = {
                    Icon(
                        imageVector = tab.third,
                        contentDescription = tab.second,
                        modifier = Modifier.size(20.dp),
                        tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                    )
                },
                text = {
                    Text(
                        text = tab.second,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 13.sp,
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                },
                modifier = Modifier.testTag("tab_${tab.first}")
            )
        }
    }
}

@Composable
fun CategoryScroller(
    categories: List<XtreamCategory>,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(categories) { category ->
            val isSelected = selectedCategory == category.categoryId
            FilterChip(
                selected = isSelected,
                onClick = { onSelectCategory(category.categoryId) },
                label = { Text(text = category.categoryName, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                shape = RoundedCornerShape(16.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    containerColor = MaterialTheme.colorScheme.surface,
                    labelColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                ),
                modifier = Modifier.testTag("category_chip_${category.categoryId}")
            )
        }
    }
}

@Composable
fun ChannelCard(
    stream: XtreamStream,
    isFavorite: Boolean,
    type: String,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onPlay() }
            .testTag("channel_card_${stream.streamId}"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Channel Cover/Icon with Image Loading
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                ) {
                    if (!stream.streamIcon.isNullOrBlank()) {
                        AsyncImage(
                            model = stream.streamIcon,
                            contentDescription = stream.name,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        // Icon fallback based on mode
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (type == "live") Icons.Default.Tv else Icons.Default.Movie,
                                contentDescription = null,
                                modifier = Modifier.size(36.dp),
                                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.15f)
                            )
                        }
                    }

                    // Channel Number Badge (If Live)
                    if (stream.num != null && stream.num > 0) {
                        Surface(
                            modifier = Modifier
                                .padding(6.dp)
                                .align(Alignment.TopStart),
                            color = Color.Black.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "#${stream.num}",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    Text(
                        text = stream.name,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (type == "live") "CANLI TV" else if (type == "movie") "SİNEMA" else "DİZİ SEZONU",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 10.sp
                    )
                }
            }

            // Favorite Overlay Trigger Button
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .testTag("fav_btn_${stream.streamId}")
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "Favoriye Ekle",
                    tint = if (isFavorite) FavoriteGold else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
fun FavoriteChannelCard(
    favorite: FavoriteChannel,
    onPlay: () -> Unit,
    onRemove: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onPlay() }
            .testTag("fav_channel_${favorite.streamId}"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(114.dp)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                ) {
                    if (!favorite.iconUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = favorite.iconUrl,
                            contentDescription = favorite.name,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (favorite.type == "live") Icons.Default.Tv else Icons.Default.Movie,
                                contentDescription = null,
                                modifier = Modifier.size(36.dp),
                                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.15f)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    Text(
                        text = favorite.name,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (favorite.type == "live") "CANLI FAVORİ" else "FAVORİ FİLM",
                        style = MaterialTheme.typography.labelSmall,
                        color = FavoriteGold,
                        fontSize = 10.sp
                    )
                }
            }

            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = "Favoriden Kaldır",
                    tint = FavoriteGold,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
fun EmptyStateView(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    message: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.7f),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.25f)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = message,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                lineHeight = 20.sp
            )
        }
    }
}

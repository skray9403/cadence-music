package com.cadence.music.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cadence.music.model.PlayerUiState
import com.cadence.music.model.Track
import com.cadence.music.ui.components.ArtworkThumb
import com.cadence.music.ui.components.LivingAuraBackdrop

@Composable
fun SearchScreen(
    uiState: PlayerUiState,
    scrollConnection: NestedScrollConnection,
    bottomInsetPadding: Dp,
    onQueryChange: (String) -> Unit,
    onPlayTrack: (Track) -> Unit
) {
    val results = remember(uiState.tracks, uiState.searchQuery) { uiState.searchResults }
    val activePalette = uiState.currentTrack?.paletteKey ?: "cobalt"
    val moods = remember {
        listOf(
            Triple("Late Night", "cobalt", "Nocturne"),
            Triple("Focus", "amber", "Amber"),
            Triple("Ambient", "sage", "Emerald"),
            Triple("Electronic", "terracotta", "Velvet")
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LivingAuraBackdrop(paletteKey = activePalette)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollConnection)
                .statusBarsPadding()
                .imePadding(),
            contentPadding = PaddingValues(top = 12.dp, bottom = bottomInsetPadding),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            item(key = "search_header") {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                    Text(
                        text = "EXPLORE COLLECTION",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Search",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            item(key = "search_input") {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Artists, songs, or albums") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }

            if (uiState.searchQuery.isBlank()) {
                item(key = "moods_title") {
                    Text(
                        text = "Browse Moods",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 6.dp)
                    )
                }
                item(key = "moods_grid") {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        moods.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { (label, palette, queryHint) ->
                                    val shape = RoundedCornerShape(16.dp)
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(84.dp),
                                        shape = shape,
                                        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.16f)),
                                        onClick = { onQueryChange(queryHint) }
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize()) {
                                            ArtworkThumb(
                                                artUri = null,
                                                paletteKey = palette,
                                                contentDescription = label,
                                                shape = shape,
                                                showHairlineBorder = false,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        Brush.verticalGradient(
                                                            listOf(Color(0x44000000), Color(0xBB050508))
                                                        )
                                                    )
                                            )
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = Color.White,
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "results_title") {
                Text(
                    text = if (uiState.searchQuery.isBlank()) "All Songs (${results.size})" else "Results (${results.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp)
                )
            }

            items(results, key = { "sr_${it.id}" }) { track ->
                val isCurrent = track.id == uiState.currentTrack?.id
                TrackListRow(
                    track = track,
                    isCurrent = isCurrent,
                    isPlaying = isCurrent && uiState.isPlaying,
                    onClick = { onPlayTrack(track) }
                )
            }
        }
    }
}

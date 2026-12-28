package com.celtikarda.galerireels.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.celtikarda.galerireels.GalleryViewModel
import com.celtikarda.galerireels.R
import com.celtikarda.galerireels.SortOrder
import com.celtikarda.galerireels.VideoItem
import com.celtikarda.galerireels.VideoThumb
import com.celtikarda.galerireels.plural
import com.celtikarda.galerireels.sortVideos
import com.celtikarda.galerireels.str

/** Arama sonuçlarında seçilebilecek sıralar (karışık burada anlamsız) */
private val searchOrders = SortOrder.entries.filter { !it.mixed }

/**
 * Arama: dosya adı, klasör ya da yıl. Sonuçlar seçilen sıraya dizilir; dokunulan video Reels'te
 * açılır ve kaydırınca ızgaradaki sırayla devam eder. Reels'ten dönünce arama yerinde kalır.
 */
@Composable
fun SearchScreen(vm: GalleryViewModel, onBack: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var order by rememberSaveable { mutableStateOf(SortOrder.NEWEST) }
    val revision = vm.stats.historyRevision
    val mode = vm.stats.mediaMode
    val found = remember(query, vm.videoCount, mode) { vm.search(query) }
    val results = remember(found, order, revision) { sortVideos(found, order, vm::viewsOf) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    val gridState = rememberLazyGridState()

    // İlk açılışta yazmaya hazır; Reels'ten dönünce (yazı varken) klavye açılmaz
    LaunchedEffect(Unit) { if (query.isEmpty()) focus.requestFocus() }
    // Sıra ya da arama değişince listenin başına dön; Reels'ten dönünce kalınan yerde dur
    val shown = "$order|$query"
    var scrolledFor by rememberSaveable { mutableStateOf(shown) }
    LaunchedEffect(shown) {
        if (scrolledFor == shown) return@LaunchedEffect
        scrolledFor = shown
        gridState.scrollToItem(0)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Makara.Black)
            .statusBarsPadding()
            .imePadding()
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = str(R.string.back), tint = Makara.Cream)
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(80) },
                singleLine = true,
                placeholder = { Text(str(R.string.search_hint), style = MakaraType.Body, color = Makara.Muted) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null, tint = Makara.Muted) },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { query = ""; focus.requestFocus() }) {
                            Icon(painterResource(R.drawable.ic_close), contentDescription = str(R.string.clear), tint = Makara.Cream)
                        }
                    }
                } else null,
                textStyle = MakaraType.Body,
                shape = MakaraShape.Default,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Makara.Cream,
                    unfocusedTextColor = Makara.Cream,
                    focusedContainerColor = Makara.Surface,
                    unfocusedContainerColor = Makara.Surface,
                    focusedBorderColor = Makara.Amber,
                    unfocusedBorderColor = Makara.Outline,
                    cursorColor = Makara.Amber,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                modifier = Modifier.weight(1f).focusRequester(focus),
            )
        }

        if (query.isNotBlank() && found.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(searchOrders) { option ->
                    SortChip(option.title, selected = option == order, onClick = { order = option })
                }
            }
        }

        when {
            query.isBlank() -> Text(
                str(R.string.search_tip),
                style = MakaraType.Body,
                color = Makara.Muted,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            )
            results.isEmpty() -> Text(
                str(R.string.search_none, query.trim()),
                style = MakaraType.Body,
                color = Makara.Muted,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            )
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        plural(R.plurals.n_results, results.size, formatCount(results.size)),
                        style = MakaraType.BodySmall,
                        color = Makara.Muted,
                    )
                }
                items(results, key = { it.id }) { video ->
                    ResultTile(
                        video = video,
                        label = tileLabel(video, order, vm.viewsOf(video)),
                        onClick = {
                            keyboard?.hide()
                            vm.openSearch(results, video, query)
                        },
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.navigationBarsPadding()) }
            }
        }
    }
}

/** Karenin altındaki bilgi seçili sıraya göre değişir: boyut, süre, izlenme ya da tarih */
private fun tileLabel(video: VideoItem, order: SortOrder, views: Int): String = when (order) {
    SortOrder.LARGEST -> formatSize(video.sizeBytes)
    SortOrder.LONGEST -> if (video.isPhoto) formatDate(video.dateMillis) else formatDuration(video.durationMs)
    SortOrder.MOST_WATCHED -> "×${formatCount(views)}"
    else -> formatDate(video.dateMillis)
}

@Composable
private fun SortChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 40.dp)
            .clip(MakaraShape.Default)
            .background(if (selected) Makara.Amber else Makara.Black)
            .border(1.dp, if (selected) Makara.Amber else Makara.Outline, MakaraShape.Default)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MakaraType.Label, color = if (selected) Makara.OnAmber else Makara.Cream, maxLines = 1)
    }
}

@Composable
private fun ResultTile(video: VideoItem, label: String, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(9f / 16f)
                .clip(MakaraShape.Tile)
                .background(Makara.Surface)
        ) {
            AsyncImage(
                // Arama sonuçları az ve tek tek bakılıyor: büyük dosyaların karesi de aranır
                // (sırayla, kaydırınca iptal olur; bulunan kare diske yazılır, her yerde kullanılır)
                model = VideoThumb(video.uri, 320, allowLarge = true),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))))
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Text(label, style = MakaraType.CounterSmall, color = Makara.Cream, maxLines = 1)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            video.name,
            style = MakaraType.BodySmall,
            color = Makara.CreamSoft,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

package com.celtikarda.galerireels.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.celtikarda.galerireels.MemoryAlarm
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos

import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.unit.Dp
import com.celtikarda.galerireels.Strings
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

import com.celtikarda.galerireels.plural
import com.celtikarda.galerireels.str
import com.celtikarda.galerireels.withYear
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.celtikarda.galerireels.Album
import com.celtikarda.galerireels.GalleryViewModel
import com.celtikarda.galerireels.HomeData
import com.celtikarda.galerireels.MediaMode
import com.celtikarda.galerireels.Memories
import com.celtikarda.galerireels.R
import com.celtikarda.galerireels.SmartCategory
import com.celtikarda.galerireels.VideoItem
import com.celtikarda.galerireels.VideoThumb

/**
 * Ana ekranın verisi. Değişiklikler arka planda hesaplanır. [hidden] iken (oynatıcı açık) yeni veri
 * ekrana verilmez, video izlenirken arkada bir şey çizilmesin; ana ekran öne gelince hepsi bir kerede geçer.
 */
@Composable
private fun rememberHomeData(vm: GalleryViewModel, hidden: Boolean): HomeData {
    // İlk açılışta ekran boş gelmesin diye bir kez burada hesaplanır
    val latest = remember { mutableStateOf(Snapshot.withoutReadObservation { vm.homeData() }, referentialEqualityPolicy()) }
    LaunchedEffect(vm) {
        // İlk kare çizilsin, aynı hesap onunla yarışmasın
        repeat(2) { withFrameNanos { } }
        snapshotFlow { vm.homeData() }
            .map { it.reusing(latest.value) }
            .flowOn(Dispatchers.Default)
            .collect { latest.value = it }
    }
    val shown = remember { arrayOf(latest.value) }
    // Gizliyken `latest` okunmaz: okunsaydı her değişiklik ana ekranı arkada yeniden çizerdi
    if (!hidden) shown[0] = latest.value
    return shown[0]
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumsScreen(
    vm: GalleryViewModel,
    /** Oynatıcı açık, ana ekran arkasında bekliyor ([Backstage]) */
    hidden: Boolean,
    partialAccess: Boolean,
    onSelectMore: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRecap: () -> Unit,
    onOpenYearRecap: (Int) -> Unit,
    onOpenSearch: () -> Unit,
    contentBottomPadding: Dp,
) {
    val data = rememberHomeData(vm, hidden)
    val mode = data.mode
    val context = LocalContext.current
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
    var pendingHide by remember { mutableStateOf<Album?>(null) }
    var cleanupOpen by rememberSaveable { mutableStateOf(false) }

    val currentRecap = data.recap
    val yearRecap = data.yearRecap
    val memories = data.memories
    val reels = data.reels
    // Kaldığın yer Compose durumu değil, kaydı oynatıcı yazar: ana ekran öne gelince yeniden okunur
    val resume = remember(data, hidden) { Snapshot.withoutReadObservation { vm.resumeCandidate() } }

    // Ay makarası: en başta "BUGÜN" (tarihte bugün ve bugün için seçilenler), sonra aylar
    val today = data.today
    val todayCount = today.size
    // Android 13+: bildirim izni bir kez, ilk anıda ya da ikinci gün sorulur (ilk dakikada değil)
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.stats.updateMemoriesNotify(granted)
        if (granted) MemoryAlarm.schedule(context)
    }
    val askNotify = (memories.isNotEmpty() || vm.stats.activeDayCount > 1) && todayCount > 0 && Build.VERSION.SDK_INT >= 33 && !vm.stats.notifyAsked && !MemoryAlarm.canNotify(context)
    val chipCount = reels.size + if (todayCount > 0) 1 else 0
    var selectedChip by rememberSaveable { mutableIntStateOf(0) }
    if (selectedChip >= chipCount) selectedChip = 0
    val showingToday = todayCount > 0 && selectedChip == 0
    val selectedReel = if (showingToday) null else reels.getOrNull(selectedChip - if (todayCount > 0) 1 else 0)
    val fullMonth = remember(Strings.locale) { DateTimeFormatter.ofPattern("LLLL", Strings.locale) }

    val gridState = rememberLazyGridState()

    // Kareye dokununca video oradan büyüyerek açılır
    val motion = LocalHomeMotion.current
    val fly = { key: String, video: VideoItem, go: () -> Unit -> motion?.open(key, video, go) ?: go() }
    // Ay ya da medya modu değişince şeride yeni film sarılır; yön düğmelerin sırasına göre
    val roll = @Composable { key: String, items: List<VideoItem>, open: (VideoItem) -> Unit ->
        val full = "${mode.name}/$key"
        val order = mode.ordinal * 1000 + selectedChip
        remember(full, order, items) { FilmRoll(full, order, items) { video -> fly("film/$full/${video.id}", video) { open(video) } } }
    }

    // Normal ayarda 2 sütun (K4 Katmanlı Kutu); yazı çok büyütülünce 1 sütuna iner
    val tileMin = (140 * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)).dp
    val full: (LazyGridItemSpanScope) -> GridItemSpan = { GridItemSpan(it.maxLineSpan) }
    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(tileMin),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = full) {
                Column(Modifier.statusBarsPadding().padding(top = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "GaleriReels".upper(),
                            style = MakaraType.Display,
                            color = Makara.Cream,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onOpenSearch, modifier = Modifier.size(44.dp)) {
                            Icon(painterResource(R.drawable.ic_search), contentDescription = str(R.string.search), tint = Makara.Cream)
                        }
                        IconButton(onClick = onOpenSettings, modifier = Modifier.size(44.dp)) {
                            Icon(painterResource(R.drawable.ic_settings), contentDescription = str(R.string.settings), tint = Makara.Cream)
                        }
                    }
                    // Seçim hemen görünür, yeni türün içeriği hesaplanınca arkasından gelir
                    MediaModeSelector(current = vm.stats.mediaMode, countOf = { data.counts.getValue(it) }, onSelect = vm::setMediaMode)
                    if (partialAccess) {
                        Spacer(Modifier.height(8.dp))
                        WarningStrip(str(R.string.limited_access), onSelectMore)
                    }
                    if (vm.stats.loaded && vm.stats.folder == null) {
                        Spacer(Modifier.height(8.dp))
                        WarningStrip(str(R.string.not_backed_up), onOpenSettings)
                    }
                }
            }

            // 20 Aralık–15 Ocak: yıl özeti en üstte, herkes görsün
            if (yearRecap != null && yearRecap.showable) {
                item(span = full) {
                    YearRecapTile(yearRecap, onClick = { onOpenYearRecap(yearRecap.year) })
                }
            }

            resume?.let { (video, position) ->
                item(span = full) {
                    ResumeCard(video, position, onClick = { fly(resumeKey(video), video, vm::openResume) }, modifier = Modifier.padding(top = 8.dp))
                }
            }

            if (data.recent.isNotEmpty()) {
                item(span = full) {
                    Column {
                        SectionTitle(str(if (mode == MediaMode.PHOTOS) R.string.recent_photos else R.string.recent))
                        Spacer(Modifier.height(8.dp))
                        LazyRow(state = rememberStripState(data.recent), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(data.recent, key = { it.video.id }) { (video, views) ->
                                SmallFrame(video, views, onClick = { fly(recentKey(video), video) { vm.openRecent(video) } })
                            }
                        }
                    }
                }
            }

            val showMonth = currentRecap.hasActivity
            val showCleanup = data.freeable > 0
            if (showMonth || showCleanup) {
                item(span = full) {
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (showMonth) {
                            ThisMonthTile(
                                recap = currentRecap,
                                onClick = onOpenRecap,
                                modifier = Modifier.weight(2f).fillMaxHeight(),
                            )
                        }
                        if (showCleanup) {
                            CleanupTile(
                                bytes = data.freeable,
                                onClick = { cleanupOpen = true },
                                modifier = Modifier.weight(if (showMonth) 1.2f else 1f).fillMaxHeight(),
                            )
                        }
                    }
                }
            }

            if (chipCount > 0) {
                item(span = full) {
                    Column {
                        MonthChips(reels = reels, selected = selectedChip, onSelect = { selectedChip = it }, todayCount = todayCount)
                        Spacer(Modifier.height(14.dp))
                        if (showingToday) {
                            if (askNotify) {
                                NotifyAskStrip(
                                    onYes = {
                                        vm.stats.markNotifyAsked()
                                        notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    },
                                    onNo = {
                                        vm.stats.markNotifyAsked()
                                        vm.stats.updateMemoriesNotify(false)
                                    },
                                )
                                Spacer(Modifier.height(10.dp))
                            }
                            val onlyMemories = memories.size == todayCount
                            FilmStrip(
                                title = str(if (onlyMemories) R.string.memories_reel else R.string.today_reel),
                                hint = when {
                                    onlyMemories -> remember(memories) { Memories.whenText(memories) }
                                    memories.isNotEmpty() -> remember(memories) { str(R.string.today_hint_memories, Memories.whenText(memories)) }
                                    else -> plural(R.plurals.today_hint, todayCount, formatCount(todayCount))
                                },
                                roll = roll("bugun", today, vm::openToday),
                                onPlay = { vm.openToday(today.first()) },
                            )
                        } else if (selectedReel != null) {
                            FilmStrip(
                                title = str(R.string.month_reel, withYear(fullMonth.format(selectedReel.month), selectedReel.month)),
                                roll = roll("${selectedReel.month}", selectedReel.items) { vm.openMonth(selectedReel, it) },
                                onPlay = { vm.openMonth(selectedReel, selectedReel.items.first()) },
                            )
                        }
                    }
                }
            }

            if (data.mosaic.isNotEmpty()) {
                item(span = full) {
                    Column {
                        SectionTitle(str(if (mode == MediaMode.PHOTOS) R.string.most_watched_photos else R.string.most_watched))
                        Text(str(if (mode == MediaMode.PHOTOS) R.string.most_watched_hint_photos else R.string.most_watched_hint), style = MakaraType.BodySmall, color = Makara.Muted)
                        Spacer(Modifier.height(8.dp))
                        MostWatchedMosaic(data.mosaic, onItem = { fly(mosaicKey(it), it) { vm.openMostWatched(it) } })
                    }
                }
            }

            if (data.mostLiked.isNotEmpty()) {
                item(span = full) {
                    FilmStrip(
                        title = str(R.string.most_liked),
                        roll = remember(data.mostLiked) {
                            FilmRoll("begenilen", 0, data.mostLiked) { fly("film/begenilen/${it.id}", it) { vm.openMostLiked(it) } }
                        },
                        onPlay = { vm.openMostLiked(data.mostLiked.first()) },
                    )
                }
            }

            item(span = full) {
                // Gizleme bir klasöre basılı tutunca açılan menüde; gizlenenler varsa başlığın ⋮ menüsünden açılır
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    SectionTitle(str(R.string.canisters), modifier = Modifier.weight(1f))
                    if (data.hiddenCount > 0) {
                        var headerMenuOpen by remember { mutableStateOf(false) }
                        Box {
                            IconButton(onClick = { headerMenuOpen = true }, modifier = Modifier.size(44.dp)) {
                                Icon(
                                    painterResource(R.drawable.ic_more_vert),
                                    contentDescription = str(R.string.folder_options),
                                    tint = Makara.Muted,
                                )
                            }
                            DropdownMenu(expanded = headerMenuOpen, onDismissRequest = { headerMenuOpen = false }) {
                                DropdownMenuItem(
                                    // PIN varken kaç klasör gizlendiği de görünmez
                                    text = { Text(if (vm.hiddenLock.hasPin) str(R.string.hidden_folders) else str(R.string.hidden_folders_count, formatCount(data.hiddenCount))) },
                                    leadingIcon = {
                                        Icon(painterResource(R.drawable.ic_visibility_off), contentDescription = null, tint = Makara.Cream)
                                    },
                                    onClick = {
                                        headerMenuOpen = false
                                        onOpenSettings()
                                    },
                                )
                            }
                        }
                    }
                }
            }

            items(data.collections, key = { it.id }) { album ->
                Canister(album, mode, onClick = { vm.open(album) }, onLongClick = null, collection = true)
            }
            items(data.folders, key = { it.id }) { album ->
                FolderCanister(album, mode, onClick = { vm.open(album) }, onHide = { pendingHide = album })
            }

            item(span = full) {
                Text(
                    "GaleriReels $version",
                    style = MakaraType.BodySmall,
                    color = Makara.Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = contentBottomPadding),
                )
            }
        }

        YearRail(
            years = data.years,
            activeYear = selectedReel?.month?.year,
            scrolling = { gridState.isScrollInProgress },
            onPick = vm::openYear,
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 6.dp),
        )

        // Aralık-Ocak: kar yağar
        WinterLayer(enabled = vm.stats.seasonalEffects, hidden = hidden)
    }

    // Pencereler oynatıcının üstüne çıkmasın (ör. bildirimden video açılınca)
    if (hidden) return
    if (cleanupOpen) CleanupSheet(vm, onDismiss = { cleanupOpen = false })

    pendingHide?.let { folder ->
        AlertDialog(
            onDismissRequest = { pendingHide = null },
            containerColor = appColors.card,
            titleContentColor = appColors.textPrimary,
            textContentColor = appColors.textSecondary,
            title = { Text(str(R.string.hide_folder_q, folder.name), fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    str(R.string.hide_folder_body, plural(R.plurals.n_videos, folder.count, formatCount(folder.count)))
                )
            },
            dismissButton = {
                TextButton(onClick = { pendingHide = null }) {
                    Text(str(R.string.cancel), color = appColors.textSecondary)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.hideAlbum(folder.id)
                        pendingHide = null
                    }
                ) {
                    Text(str(R.string.hide), color = Makara.Amber, fontWeight = FontWeight.SemiBold)
                }
            },
        )
    }
}

/** Temizlik seçenekleri (ana ekrandaki Temizlik kutusu ve Sen sekmesi ortak açar) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CleanupSheet(vm: GalleryViewModel, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Makara.Surface) {
        val unwatched = vm.unwatched()
        val duplicates = vm.duplicateCopies
        CleanupCard(
            mode = vm.stats.mediaMode,
            unwatchedCount = unwatched.size,
            unwatchedBytes = unwatched.sumOf { it.sizeBytes },
            cleanedToday = vm.stats.cleanedToday,
            duplicateCount = duplicates.size,
            duplicateBytes = duplicates.sumOf { it.sizeBytes },
            onStart = { onDismiss(); vm.openCleanup() },
            onStartDuplicates = { onDismiss(); vm.openDuplicateCleanup() },
            smartGroups = vm.smartGroups(),
            onStartSmart = { onDismiss(); vm.openSmartCleanup(it) },
        )
        Spacer(Modifier.navigationBarsPadding().height(16.dp))
    }
}

/** Sınırlı erişim / yedeklenmiyor uyarısı: ince kehribar kenarlı şerit */
@Composable
private fun WarningStrip(text: String, onClick: () -> Unit) {
    Text(
        text,
        style = MakaraType.Label,
        color = Makara.Cream,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(MakaraShape.Default)
            .border(1.dp, Makara.Amber, MakaraShape.Default)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    )
}

/** Klasör kutusu: basılı tutunca "Klasörü gizle" menüsü */
@Composable
private fun FolderCanister(album: Album, mode: MediaMode, onClick: () -> Unit, onHide: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    Box {
        Canister(album, mode, onClick = onClick, onLongClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            menuOpen = true
        })
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(str(R.string.hide_folder)) },
                leadingIcon = {
                    Icon(painterResource(R.drawable.ic_visibility_off), contentDescription = null, tint = Makara.Cream)
                },
                onClick = {
                    menuOpen = false
                    onHide()
                },
            )
        }
    }
}

/** Temizlik modunun girişi (Seçenek 2 — İzleme Odası): İzlenmeyen + Kopyalar bento ikilisi + akıllı etiketler */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CleanupCard(
    mode: MediaMode,
    unwatchedCount: Int,
    unwatchedBytes: Long,
    cleanedToday: Long,
    duplicateCount: Int,
    duplicateBytes: Long,
    onStart: () -> Unit,
    onStartDuplicates: () -> Unit,
    smartGroups: Map<SmartCategory, List<VideoItem>>,
    onStartSmart: (SmartCategory) -> Unit,
) {
    val unwatchedLabel = str(if (mode == MediaMode.PHOTOS) R.string.cleanup_unviewed_short else R.string.cleanup_unwatched_short)
    val smart = SmartCategory.entries.mapNotNull { c -> smartGroups[c]?.takeIf { it.isNotEmpty() }?.let { c to it } }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(str(R.string.cleanup).upper(), style = MakaraType.Display, color = Makara.Cream)
            if (cleanedToday > 0) {
                Text(
                    str(R.string.cleaned_today, formatSize(cleanedToday)),
                    style = MakaraType.Label,
                    color = Makara.Amber,
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        // Bento ikilisi: İzlenmeyen (kehribar) + varsa Kopyalar (surface-high)
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 112.dp)
                    .clip(MakaraShape.Tile)
                    .background(Makara.Amber)
                    .clickable(onClick = onStart)
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(unwatchedLabel.upper(), style = MakaraType.Overline, color = Makara.OnAmber.copy(alpha = 0.72f), maxLines = 1)
                Spacer(Modifier.height(10.dp))
                Column {
                    Text(
                        if (unwatchedCount > 0) formatSize(unwatchedBytes).upper() else str(R.string.start).upper(),
                        style = MakaraType.Display,
                        color = Makara.OnAmber,
                        maxLines = 1,
                        softWrap = false,
                        autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = MakaraType.Display.fontSize),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (unwatchedCount > 0) "${mode.count(unwatchedCount)} →" else str(R.string.cleanup_hint),
                        style = MakaraType.BodySmall,
                        color = Makara.OnAmber,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (duplicateCount > 0) {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .heightIn(min = 112.dp)
                        .clip(MakaraShape.Tile)
                        .background(Makara.SurfaceHigh)
                        .clickable(onClick = onStartDuplicates)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(str(R.string.cleanup_duplicates_short).upper(), style = MakaraType.Overline, color = Makara.Amber, maxLines = 1)
                    Spacer(Modifier.height(10.dp))
                    Column {
                        Text(
                            formatSize(duplicateBytes).upper(),
                            style = MakaraType.Display,
                            color = Makara.Cream,
                            maxLines = 1,
                            softWrap = false,
                            autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = MakaraType.Display.fontSize),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${mode.count(duplicateCount)} →",
                            style = MakaraType.BodySmall,
                            color = Makara.Muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        if (smart.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text(str(R.string.cleanup_smart_categories).upper(), style = MakaraType.Overline, color = Makara.Muted)
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for ((category, list) in smart) {
                    val bytes = list.sumOf { it.sizeBytes }
                    Box(
                        Modifier
                            .heightIn(min = 44.dp)
                            .clip(MakaraShape.Default)
                            .background(Makara.SurfaceHigh)
                            .border(1.dp, Makara.Outline, MakaraShape.Default)
                            .clickable { onStartSmart(category) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            category.row(category.countText(mode, list.size), formatSize(bytes)),
                            style = MakaraType.Label,
                            color = Makara.CreamSoft,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** "Böyle günlerde haber verelim mi?" şeridi: Tarihte bugün makarasının üstünde, bir kez */
@Composable
private fun NotifyAskStrip(onYes: () -> Unit, onNo: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MakaraShape.Default)
            .background(Makara.SurfaceHigh)
            .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 4.dp)
    ) {
        Text(str(R.string.notify_ask), style = MakaraType.Title, color = Makara.Cream)
        Spacer(Modifier.height(2.dp))
        Text(str(R.string.notify_ask_body), style = MakaraType.BodySmall, color = Makara.Muted, modifier = Modifier.padding(end = 8.dp))
        Row(Modifier.align(Alignment.End)) {
            TextButton(onClick = onNo) { Text(str(R.string.notify_no), style = MakaraType.Label, color = Makara.Muted) }
            TextButton(onClick = onYes) { Text(str(R.string.notify_yes), style = MakaraType.Label, color = Makara.Amber) }
        }
    }
}

package com.celtikarda.galerireels.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.celtikarda.galerireels.GalleryViewModel
import com.celtikarda.galerireels.Playlist
import com.celtikarda.galerireels.R
import com.celtikarda.galerireels.StatsStore
import com.celtikarda.galerireels.VideoItem
import com.celtikarda.galerireels.VideoThumb
import com.celtikarda.galerireels.frameNumber
import com.celtikarda.galerireels.str

/** Listeler sekmesi: Makara Şeridi (L1) — kutusuz, her listenin ilk 3–4 karesi yatay şerit hâlinde görünür */
@Composable
fun ListsScreen(vm: GalleryViewModel, contentBottomPadding: Dp) {
    val lists = vm.stats.playlists
    var creating by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Playlist?>(null) }
    var deleting by remember { mutableStateOf<Playlist?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = contentBottomPadding)
    ) {
        SectionTitle(str(R.string.tab_lists), action = str(R.string.new_list_action), onAction = { creating = true })
        Spacer(Modifier.height(8.dp))
        if (lists.isEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(str(R.string.lists_empty), style = MakaraType.Body, color = Makara.Muted)
        } else {
            lists.forEachIndexed { index, list ->
                PlaylistStrip(
                    list = list,
                    vm = vm,
                    showDivider = index < lists.lastIndex,
                    onRename = { renaming = list },
                    onDelete = { deleting = list },
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(str(R.string.lists_hint), style = MakaraType.BodySmall, color = Makara.Muted)
        }
    }
    if (creating) {
        PlaylistNameDialog(
            title = str(R.string.new_list),
            initial = "",
            confirm = str(R.string.create),
            onConfirm = { name -> vm.stats.createPlaylist(name); creating = false },
            onDismiss = { creating = false },
        )
    }
    renaming?.let { list ->
        PlaylistNameDialog(
            title = str(R.string.rename),
            initial = list.name,
            confirm = str(R.string.save),
            onConfirm = { name -> vm.stats.renamePlaylist(list.id, name); renaming = null },
            onDismiss = { renaming = null },
        )
    }
    deleting?.let { list ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            containerColor = Makara.Surface,
            titleContentColor = Makara.Cream,
            textContentColor = Makara.Muted,
            title = { Text(str(R.string.delete_list_q, list.name), fontWeight = FontWeight.SemiBold) },
            text = { Text(str(R.string.delete_list_body)) },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(str(R.string.cancel)) } },
            confirmButton = {
                TextButton(onClick = {
                    vm.stats.deletePlaylist(list.id)
                    deleting = null
                }) { Text(str(R.string.delete), color = Makara.Error) }
            },
        )
    }
}

private val StripThumbShape = RoundedCornerShape(3.dp)

/** Bir liste şeridi (L1): üstte başlık + süre/boyut + kehribar sayaç + ⋮, altında 4'lü yatay kare şeridi */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlaylistStrip(
    list: Playlist,
    vm: GalleryViewModel,
    showDivider: Boolean,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val items = remember(list.keys, vm.videoCount, vm.stats.mediaMode) { vm.playlistItems(list) }
    val album = remember(list.id, list.name, items) { vm.playlistAlbum(list) }
    val openMenu = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        menuOpen = true
    }
    val totalDurationMs = remember(items) { items.sumOf { if (it.isPhoto) 0L else it.durationMs } }
    val totalBytes = remember(items) { items.sumOf { it.sizeBytes } }
    val subtitle = when {
        items.isEmpty() -> str(R.string.list_empty_short)
        totalDurationMs > 0L -> "${formatWatchTime(totalDurationMs)} · ${formatSize(totalBytes)}"
        else -> formatSize(totalBytes)
    }

    Column(
        Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { if (album != null) vm.open(album) else openMenu() },
                onLongClick = openMenu,
            )
            .padding(vertical = 14.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(list.name, style = MakaraType.Title, color = Makara.Cream, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MakaraType.BodySmall, color = Makara.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                frameNumber(items.size),
                style = MakaraType.Counter,
                color = if (items.isNotEmpty()) Makara.Amber else Makara.Muted,
            )
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(44.dp)) {
                    Icon(
                        painterResource(R.drawable.ic_more_vert),
                        contentDescription = list.name,
                        tint = Makara.Muted,
                        modifier = Modifier.size(18.dp),
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(str(R.string.rename)) },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_edit), contentDescription = null, tint = Makara.Cream) },
                        onClick = {
                            menuOpen = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(str(R.string.delete_list)) },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_delete), contentDescription = null, tint = Makara.Cream) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        }
        if (items.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            val showOverflow = items.size > 4
            val previews = if (showOverflow) items.take(3) else items.take(4)
            Row(
                Modifier.fillMaxWidth().height(84.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                previews.forEach { video ->
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(StripThumbShape)
                            .background(Makara.Surface)
                    ) {
                        AsyncImage(
                            model = VideoThumb(video.uri, 240),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                if (showOverflow) {
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(StripThumbShape)
                            .background(Makara.Surface),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("+${items.size - 3}", style = MakaraType.Counter, color = Makara.Muted)
                    }
                } else {
                    repeat(4 - previews.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
    if (showDivider) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Makara.Outline))
    }
}

/** Liste adı sorma penceresi (yeni liste ve yeniden adlandırma) */
@Composable
internal fun PlaylistNameDialog(title: String, initial: String, confirm: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val valid = name.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = appColors.card,
        titleContentColor = appColors.textPrimary,
        textContentColor = appColors.textSecondary,
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(StatsStore.MAX_PLAYLIST_NAME) },
                singleLine = true,
                placeholder = { Text(str(R.string.list_name_hint)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (valid) onConfirm(name) }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(str(R.string.cancel)) } },
        confirmButton = { TextButton(onClick = { onConfirm(name) }, enabled = valid) { Text(confirm) } },
    )
}

/**
 * Reels ⋮ › Listeye ekle: her liste bir onay kutusu, dokununca video listeye girer ya da çıkar
 * (bir video birden çok listede olabilir). En altta yeni liste; açılan listeye video hemen eklenir.
 */
@Composable
internal fun AddToPlaylistDialog(vm: GalleryViewModel, item: VideoItem, onDismiss: () -> Unit) {
    var creating by remember { mutableStateOf(false) }
    val lists = vm.stats.playlists
    if (creating) {
        PlaylistNameDialog(
            title = str(R.string.new_list),
            initial = "",
            confirm = str(R.string.create),
            onConfirm = { name ->
                vm.stats.createPlaylist(name)?.let { id -> vm.stats.togglePlaylistItem(id, item.key) }
                creating = false
            },
            onDismiss = { creating = false },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = appColors.card,
        titleContentColor = appColors.textPrimary,
        textContentColor = appColors.textPrimary,
        title = { Text(str(R.string.add_to_list), fontWeight = FontWeight.SemiBold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                lists.forEach { list ->
                    val inside = item.key in list.keys
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(MakaraShape.Small)
                            .clickable(role = Role.Checkbox) { vm.stats.togglePlaylistItem(list.id, item.key) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = inside,
                            onCheckedChange = null,
                            colors = CheckboxDefaults.colors(checkedColor = Makara.Amber, checkmarkColor = Makara.OnAmber),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(list.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(MakaraShape.Small)
                        .clickable(role = Role.Button) { creating = true },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(str(R.string.new_list_action), color = Makara.Amber, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(str(R.string.ok)) } },
    )
}

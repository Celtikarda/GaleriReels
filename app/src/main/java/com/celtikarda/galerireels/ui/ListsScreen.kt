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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import com.celtikarda.galerireels.GalleryViewModel
import com.celtikarda.galerireels.Playlist
import com.celtikarda.galerireels.R
import com.celtikarda.galerireels.StatsStore
import com.celtikarda.galerireels.VideoItem
import com.celtikarda.galerireels.str

/** Listeler sekmesi: kendi listelerin (VLC'deki oynatma listeleri gibi); videolar Reels'te ⋮ › Listeye ekle ile eklenir */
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
        Spacer(Modifier.height(12.dp))
        if (lists.isEmpty()) {
            Text(str(R.string.lists_empty), style = MakaraType.Body, color = Makara.Muted)
        } else {
            // Ana ekrandaki KUTULAR gibi üç sütun
            lists.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { list ->
                        PlaylistCanister(
                            list = list,
                            vm = vm,
                            onRename = { renaming = list },
                            onDelete = { deleting = list },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(10.dp))
            }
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
            containerColor = appColors.card,
            titleContentColor = appColors.textPrimary,
            textContentColor = appColors.textSecondary,
            title = { Text(str(R.string.delete_list_q, list.name), fontWeight = FontWeight.SemiBold) },
            text = { Text(str(R.string.delete_list_body)) },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(str(R.string.cancel)) } },
            confirmButton = {
                TextButton(onClick = {
                    vm.stats.deletePlaylist(list.id)
                    deleting = null
                }) { Text(str(R.string.delete)) }
            },
        )
    }
}

/** Bir liste kutusu: dokununca oynar, basılı tutunca Yeniden adlandır / Sil. Boş listede kapak yerine liste simgesi */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlaylistCanister(list: Playlist, vm: GalleryViewModel, onRename: () -> Unit, onDelete: () -> Unit, modifier: Modifier) {
    var menuOpen by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val album = vm.playlistAlbum(list)
    val openMenu = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        menuOpen = true
    }
    Box(modifier) {
        if (album != null) {
            Canister(album, vm.stats.mediaMode, onClick = { vm.open(album) }, onLongClick = openMenu)
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(MakaraShape.Default)
                    .background(Makara.Surface)
                    .combinedClickable(onClick = openMenu, onLongClick = openMenu)
                    .semantics(mergeDescendants = true) { contentDescription = "${list.name}, ${str(R.string.list_empty_short)}" }
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(CircleShape)
                        .background(Makara.SurfaceHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_tab_lists), contentDescription = null, tint = Makara.Muted, modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.height(8.dp))
                Text(list.name, style = MakaraType.Title, color = Makara.Cream, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(str(R.string.list_empty_short), style = MakaraType.CounterSmall, color = Makara.Muted, maxLines = 1)
            }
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

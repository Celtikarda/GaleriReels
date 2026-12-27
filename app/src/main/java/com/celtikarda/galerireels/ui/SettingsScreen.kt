package com.celtikarda.galerireels.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.celtikarda.galerireels.AppLanguage
import com.celtikarda.galerireels.BuildConfig
import com.celtikarda.galerireels.DecoderCheck
import com.celtikarda.galerireels.GalleryViewModel
import com.celtikarda.galerireels.MediaActions
import com.celtikarda.galerireels.MediaRepository
import com.celtikarda.galerireels.MemoryAlarm
import com.celtikarda.galerireels.R
import com.celtikarda.galerireels.TrashedVideo
import com.celtikarda.galerireels.UpdateChecker
import com.celtikarda.galerireels.VideoItem
import com.celtikarda.galerireels.plural
import com.celtikarda.galerireels.str
import java.time.LocalDate
import kotlinx.coroutines.launch

/** Uyarı rengi: Makara'da kehribar (kehribar = dikkat/eylem) */
private val WarningOrange = Makara.Amber

/** Kayıt klasörü simgesi: her şey yolundaysa sade krem, klasör yoksa kehribar uyarı */
internal fun folderStatusTint(hasFolder: Boolean, palette: AppColors): Color =
    if (hasFolder) palette.textPrimary else WarningOrange

@Composable
fun SettingsScreen(vm: GalleryViewModel, onPickFolder: () -> Unit, onBack: () -> Unit) {
    val stats = vm.stats
    val context = LocalContext.current
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
    // Ayarlardan izin verip dönünce durumu yeniden oku

    // Çöp kutusu: 30 günü dolup telefonun sildiklerini listeden düş
    LaunchedEffect(Unit) {
        val ids = stats.trashed.map { it.id }
        if (ids.isNotEmpty()) {
            val still = MediaRepository.trashedIds(context, ids)
            stats.recordDeleted(ids.filterNot { it in still }.toSet())
        }
    }
    // Arka planda oynatma açılınca bildirim çubuğundaki oynatıcı için izin (Android 13+)
    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val turnOnBackgroundPlay = {
        stats.updateBackgroundPlay(true)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    // Anı bildirimi açılırken izin yoksa sorulur; verilmezse açılmaz
    val memoriesPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        stats.updateMemoriesNotify(granted)
        if (granted) MemoryAlarm.schedule(context)
    }
    val turnOnMemories = {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            memoriesPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            stats.updateMemoriesNotify(true)
            MemoryAlarm.schedule(context)
        }
    }
    // Geri getirme / kalıcı silme: Android önce kullanıcıya sorar
    var pendingTrash by remember { mutableStateOf<Pair<List<Long>, Boolean>?>(null) }
    val trashLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val (ids, restore) = pendingTrash ?: return@rememberLauncherForActivityResult
        pendingTrash = null
        if (result.resultCode == Activity.RESULT_OK) {
            if (restore) {
                stats.recordRestored(ids.toSet())
                vm.reloadVideos()
            } else {
                stats.recordDeleted(ids.toSet())
            }
        }
    }
    val trashAction = { items: List<TrashedVideo>, restore: Boolean ->
        val uris = items.map { MediaRepository.uriOf(it.id, it.isPhoto) }
        val ids = items.map { it.id }
        val request = if (restore) MediaActions.trashRequest(context, uris, trash = false) else MediaActions.deleteRequest(context, uris)
        if (request != null) {
            pendingTrash = ids to restore
            trashLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
        }
    }

    val language = remember { AppLanguage.current(context) }
    // Kenar ayarının üstünde durduğu kare: en son izlediğin, yoksa galerinin ilki
    val edgeCover = remember { vm.recentVideos(1).firstOrNull() ?: vm.albumTiles().firstOrNull()?.cover }
    var rightEdge by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 40.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.offset(x = (-10).dp).padding(top = 8.dp)) {
            IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = str(R.string.back), tint = Makara.Cream)
            }
            Spacer(Modifier.width(6.dp))
            Text(str(R.string.settings).upper(), style = MakaraType.Display, color = Makara.Cream, modifier = Modifier.semantics { heading() })
        }

        SaveFolderCard(vm, onPickFolder)

        SettingsHeading(str(R.string.general))
        SettingTitle(str(R.string.media_mode))
        MediaModeSelector(current = stats.mediaMode, countOf = vm::countIn, onSelect = vm::setMediaMode)
        SettingTitle(str(R.string.language), Modifier.padding(top = 20.dp))
        // Dil adları her dilde kendi dilinde yazılır ki yanlış dilde kalan kullanıcı da bulabilsin.
        // Seçince Activity yeniden oluşur ve her şey o dilde açılır.
        UnderlineTabs(
            options = AppLanguage.options,
            selected = language,
            label = { tag ->
                when (tag) {
                    "tr" -> "Türkçe"
                    "en" -> "English"
                    else -> str(R.string.language_system)
                }
            },
            onSelect = { tag -> if (tag != language) (context as? Activity)?.let { AppLanguage.set(it, tag) } },
        )

        SettingsHeading(str(R.string.playback))
        SettingTitle(str(R.string.when_ends_title))
        UnderlineTabs(
            options = listOf(true, false),
            selected = stats.autoAdvance,
            label = { next -> str(if (next) R.string.when_ends_next_short else R.string.when_ends_replay_short) },
            onSelect = stats::updateAutoAdvance,
        )
        SettingTitle(str(R.string.edge_hold), Modifier.padding(top = 20.dp))
        SettingHint(str(R.string.edge_hold_explain), Modifier.padding(bottom = 12.dp))
        EdgeHoldPicker(
            cover = edgeCover,
            left = stats.leftHoldAction,
            right = stats.rightHoldAction,
            rightSelected = rightEdge,
            onSelectSide = { rightEdge = it },
            onPick = { if (rightEdge) stats.updateRightHoldAction(it) else stats.updateLeftHoldAction(it) },
        )
        Spacer(Modifier.height(12.dp))
        SwitchRow(str(R.string.bg_play_title), str(R.string.bg_play_explain), stats.backgroundPlay) { on ->
            if (on) turnOnBackgroundPlay() else stats.updateBackgroundPlay(false)
        }
        SwitchRow(str(R.string.normalize_title), str(R.string.normalize_explain), stats.normalizeAudio, onChange = stats::updateNormalizeAudio)
        SwitchRow(str(R.string.volume_key_boost), str(R.string.volume_key_boost_explain), stats.volumeKeyBoost, onChange = stats::updateVolumeKeyBoost)
        SwitchRow(str(R.string.own_volume_bar), str(R.string.own_volume_bar_explain), stats.ownVolumeBar, onChange = stats::updateOwnVolumeBar)

        SettingsHeading(str(R.string.notify_effects_section))
        val memoriesOn = stats.memoriesNotify && MemoryAlarm.canNotify(context)
        SwitchRow(
            str(R.string.memories_notify_title),
            str(R.string.memories_notify_explain),
            memoriesOn,
            // Uygulamada açık ama telefon ayarlarında kapalı
            warning = if (stats.memoriesNotify && !memoriesOn) str(R.string.memories_notify_blocked) else null,
        ) { on -> if (on) turnOnMemories() else stats.updateMemoriesNotify(false) }
        SwitchRow(str(R.string.seasonal_title), str(R.string.seasonal_explain), stats.seasonalEffects, onChange = stats::updateSeasonalEffects)

        HiddenFolders(vm)

        if (MediaActions.trashSupported) {
            SettingsHeading(str(R.string.trash_section))
            val trash = stats.trashed.toList()
            if (trash.isEmpty()) {
                SettingTitle(str(R.string.trash_empty))
            } else {
                SettingTitle(str(R.string.trash_waiting, plural(R.plurals.n_items, trash.size, formatCount(trash.size)), formatSize(trash.sumOf { it.bytes })))
                SettingHint(str(R.string.trash_info))
                FlowRow(
                    Modifier.padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PillButton(str(R.string.restore), onClick = { trashAction(trash, true) })
                    PillButton(str(R.string.delete_permanently), onClick = { trashAction(trash, false) }, kind = PillKind.DANGER)
                }
            }
            SettingHint(str(R.string.trash_freed, formatSize(stats.cleanedToday), formatSize(stats.cleanedTotal)), Modifier.padding(top = 14.dp))
        }

        SettingsHeading(str(R.string.app_section))
        VersionRows(vm.updates, version ?: "")
        LinkRow(str(R.string.report_or_suggest)) { openIssueReport(context) }
        LinkRow(str(R.string.source_code), str(R.string.opens_github)) {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Celtikarda/GaleriReels"))) }
        }
    }
}

/** Beğeni ve izlenmelerin yazıldığı klasör; seçilmediyse uyarır */
@Composable
private fun SaveFolderCard(vm: GalleryViewModel, onPickFolder: () -> Unit) {
    val stats = vm.stats
    val folder = stats.folder
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 14.dp)
            .background(Makara.Surface, MakaraShape.Default)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painterResource(R.drawable.ic_folder),
                contentDescription = str(R.string.save_folder),
                tint = folderStatusTint(folder != null, appColors),
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                SettingTitle(folder?.displayPath ?: str(R.string.not_selected))
                if (folder == null) SettingHint(str(R.string.save_folder))
                else if (stats.lastFolderSave > 0) SettingHint(str(R.string.last_saved_at, formatDateTime(stats.lastFolderSave)))
            }
        }
        FlowRow(
            Modifier.padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(26.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BigNumber(formatCount(stats.totalLikes), plural(R.plurals.likes_word, stats.totalLikes))
            BigNumber(formatCount(stats.totalViews), plural(R.plurals.views_word, stats.totalViews))
            val best = stats.bestStreak()
            if (best > 0) {
                val now = stats.currentStreak()
                BigNumber(plural(R.plurals.n_days, now, formatCount(now)).upper(), str(R.string.streak_best, formatCount(best)))
            }
        }
        val warning = stats.folderError ?: if (folder == null) str(R.string.no_folder_warning) else null
        if (warning != null) SettingHint(warning, Modifier.padding(top = 14.dp), color = WarningOrange)
        SettingHint(str(R.string.reinstall_hint), Modifier.padding(top = 14.dp))
        PillButton(
            str(if (folder == null) R.string.choose_folder else R.string.change_folder),
            onClick = onPickFolder,
            modifier = Modifier.padding(top = 14.dp),
            kind = if (folder == null) PillKind.AMBER else PillKind.OUTLINE,
        )
    }
}

@Composable
private fun BigNumber(number: String, label: String) {
    Column(Modifier.semantics(mergeDescendants = true) { }) {
        Text(number, style = MakaraType.Display.copy(fontSize = 26.sp, lineHeight = 28.sp), color = Makara.Cream, maxLines = 1)
        SettingHint(label)
    }
}

@Composable
private fun HiddenFolders(vm: GalleryViewModel) {
    val context = LocalContext.current
    val hidden = vm.hiddenFolders
    val lock = vm.hiddenLock
    var pinMode by remember { mutableStateOf<PinMode?>(null) }
    pinMode?.let { mode ->
        PinDialog(
            lock = lock,
            mode = mode,
            onDone = {
                pinMode = null
                if (mode == PinMode.SET) Toast.makeText(context, str(R.string.pin_saved), Toast.LENGTH_SHORT).show()
            },
            onDismiss = { pinMode = null },
        )
    }
    SettingsHeading(str(R.string.hidden_folders))
    if (lock.hasPin && !lock.unlocked) {
        // Kilitliyken ne kaç klasör olduğu ne de adları görünür
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_lock), contentDescription = null, tint = Makara.Cream, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            SettingTitle(str(R.string.pin_locked), Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            PillButton(str(R.string.unlock), onClick = { pinMode = PinMode.UNLOCK })
        }
        return
    }
    SettingHint(str(if (hidden.isEmpty()) R.string.no_hidden else R.string.hidden_explain), Modifier.padding(bottom = 6.dp))
    hidden.forEach { album ->
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clickable { vm.open(album) },
                verticalArrangement = Arrangement.Center,
            ) {
                SettingTitle(album.name)
                SettingHint(str(R.string.hidden_album_line, plural(R.plurals.n_videos, album.count, formatCount(album.count))))
            }
            Spacer(Modifier.width(12.dp))
            PillButton(str(R.string.show), onClick = { vm.unhideAlbum(album.id) })
        }
    }
    if (hidden.size > 1) {
        PillButton(str(R.string.show_all_n, hidden.size), onClick = { vm.unhideAllAlbums() }, modifier = Modifier.padding(vertical = 6.dp))
    }
    if (lock.hasPin) {
        SettingHint(str(R.string.pin_on_explain), Modifier.padding(top = 8.dp))
        LinkRow(str(R.string.change_pin)) { pinMode = PinMode.SET }
        LinkRow(str(R.string.remove_pin)) {
            lock.removePin()
            Toast.makeText(context, str(R.string.pin_removed), Toast.LENGTH_SHORT).show()
        }
    } else {
        LinkRow(str(R.string.set_pin), str(R.string.pin_off_explain)) { pinMode = PinMode.SET }
    }
}

/** Sürüm ve güncelleme; Play sürümünde güncellemeyi Play Store yapar, yalnızca sürüm yazar */
@Composable
private fun VersionRows(updates: UpdateChecker, version: String) {
    val scope = rememberCoroutineScope()
    val update = updates.available
    var showDialog by remember { mutableStateOf(false) }
    // Elle bakınca sonuç; yoksa en son ne zaman bakıldığı
    var result by remember { mutableStateOf<String?>(null) }
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            SettingTitle(str(R.string.version_line, version))
            if (BuildConfig.UPDATE_CHECK) {
                when {
                    updates.checking -> SettingHint(str(R.string.checking))
                    update != null -> SettingHint(str(R.string.version_ready, update.version), color = Makara.Amber)
                    result != null -> SettingHint(result!!)
                    updates.lastCheck > 0L -> SettingHint(
                        if (localDate(updates.lastCheck) == LocalDate.now()) str(R.string.checked_today)
                        else str(R.string.checked_on, formatDate(updates.lastCheck))
                    )
                }
            }
        }
        if (BuildConfig.UPDATE_CHECK) {
            Spacer(Modifier.width(12.dp))
            if (update != null) {
                PillButton(str(R.string.download_update), onClick = { showDialog = true }, kind = PillKind.AMBER)
            } else {
                PillButton(
                    str(R.string.check_now),
                    enabled = !updates.checking,
                    onClick = {
                        scope.launch {
                            result = when (updates.check(force = true)) {
                                true -> null
                                false -> str(R.string.up_to_date)
                                null -> str(R.string.no_connection)
                            }
                        }
                    },
                )
            }
        }
    }
    if (BuildConfig.UPDATE_CHECK) {
        SwitchRow(str(R.string.update_notify), str(R.string.updates_explain), updates.enabled, onChange = updates::updateEnabled)
    }
    if (showDialog && update != null) UpdateDialog(update = update, onDismiss = { showDialog = false })
}

/**
 * GitHub Issues sayfasını telefon modeli, Android sürümü ve varsa video hata bilgileriyle
 * önceden doldurulmuş olarak açar (internet izni gerekmez, tarayıcıya yönlendirir).
 */
fun openIssueReport(context: Context, item: VideoItem? = null, errorText: String? = null) {
    val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "—"
    val title = when {
        item != null && item.isPhoto -> str(R.string.issue_photo, "${item.width}x${item.height}")
        item != null -> str(R.string.issue_video, "${item.width}x${item.height}")
        else -> str(R.string.issue_general)
    }
    val body = buildString {
        appendLine("### ${str(R.string.issue_description)}")
        if (errorText != null) {
            appendLine(str(R.string.issue_error, "$errorText"))
        } else {
            appendLine(str(R.string.issue_placeholder))
        }
        appendLine()
        appendLine("### ${str(R.string.issue_device_info)}")
        appendLine("- **${str(R.string.issue_app_version)}:** $version")
        appendLine("- **${str(R.string.issue_phone)}:** ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("- **Android:** ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
        if (item != null) {
            appendLine("- **Format:** ${item.mimeType ?: "—"}")
            appendLine("- **${str(R.string.resolution)}:** ${item.width} × ${item.height}")
            if (item.isPhoto) {
                appendLine("- **${str(R.string.size)}:** ${formatSize(item.sizeBytes)}")
            } else {
                val engine = when (DecoderCheck.decision(item.id)) {
                    true -> str(R.string.vlc_software)
                    false -> str(R.string.exo_hardware)
                    null -> "—"
                }
                appendLine("- **${str(R.string.size_duration)}:** ${formatSize(item.sizeBytes)} · ${formatDuration(item.durationMs)}")
                appendLine("- **${str(R.string.player)}:** $engine")
            }
        }
    }
    val url = "https://github.com/Celtikarda/GaleriReels/issues/new?title=${Uri.encode(title)}&body=${Uri.encode(body)}"
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}

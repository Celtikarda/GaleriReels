package com.celtikarda.galerireels.ui

import android.os.SystemClock
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.celtikarda.galerireels.MediaActions
import com.celtikarda.galerireels.R
import com.celtikarda.galerireels.SortOrder
import com.celtikarda.galerireels.frameSaveSupported
import com.celtikarda.galerireels.plural
import com.celtikarda.galerireels.str
import com.celtikarda.galerireels.videoEditSupported

internal data class PlayerMenuState(
    val isPhoto: Boolean,
    val favorite: Boolean,
    val likes: Int,
    val muted: Boolean,
    val boost: Float,
    val speed: Float,
    val sleepAt: Long,
    /** Uyku için seçilen süre (dakika); kapalıysa 0 */
    val sleepMinutes: Int,
    val pipSupported: Boolean,
    val abLoop: Pair<Long, Long?>?,
)

/** ⋮ menüsünün içindeki alt listeler; aynı kartın içinde açılır */
internal enum class MenuPage { SPEED, SORT, LIKES, SLEEP }

private val speedOptions = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

private val sleepOptions = listOf(0, 15, 30, 45, 60, 90)

/** Uyku zamanlayıcısının bitmesine kalan dakika (yukarı yuvarlanır, en az 1) */
internal fun sleepMinutesLeft(sleepAt: Long, now: Long): Int = (((sleepAt - now) + 59_999L) / 60_000L).coerceAtLeast(1).toInt()

/** A-B satırının sağındaki durum: Kapalı · "A 0:05, B'yi seç" · "0:05 - 0:12" */
internal fun abLoopText(loop: Pair<Long, Long?>?): String {
    val end = loop?.second
    return when {
        loop == null -> str(R.string.off)
        end == null -> str(R.string.ab_waiting_b, formatDuration(loop.first))
        else -> str(R.string.ab_between, formatDuration(loop.first), formatDuration(end))
    }
}

/**
 * Üst çubuktaki ⋮ menüsü, alttan gelen kart: en üstte aç/kapa kutuları (menü açık kalır), durumu
 * sağında yazan satırlar, işler, en altta silme modu.
 */
@Composable
internal fun PlayerMenu(
    open: Boolean,
    page: MenuPage?,
    onPage: (MenuPage?) -> Unit,
    onDismiss: () -> Unit,
    state: PlayerMenuState,
    actions: ReelActions,
    /** Geçerli sıra; null ise "Sıra" satırı yok (silme modunda) */
    sortOrder: SortOrder?,
    onPickSort: (SortOrder) -> Unit,
    /** Sağ sütuna sığmayan düğmeler: kutuların altına satır olarak eklenir */
    overflow: List<RailAction>,
) {
    // Ana listeye dönerken kayan kart içeriğini kaybetmesin
    var lastPage by remember { mutableStateOf(MenuPage.SORT) }
    if (page != null && page != lastPage) lastPage = page
    val run = { action: () -> Unit -> { onDismiss(); action() } }
    BottomSheet(
        open = open,
        title = str(R.string.more),
        inSub = page != null,
        onCloseSub = { onPage(null) },
        onDismiss = onDismiss,
        main = { MainRows(state, actions, sortOrder, overflow, enabled = page == null, onPage = onPage, run = run) },
        sub = {
            val back = { onPage(null) }
            when (lastPage) {
                MenuPage.SPEED -> SubList(str(R.string.playback_speed), back) {
                    speedOptions.forEach { option ->
                        OptionRow(
                            text = if (option == 1f) str(R.string.speed_normal, formatSpeed(option)) else formatSpeed(option),
                            selected = option == state.speed,
                        ) { actions.onPickSpeed(option); back() }
                    }
                }
                MenuPage.SORT -> SubList(str(R.string.sort_by), back) {
                    SortOrder.entries.forEach { order ->
                        OptionRow(order.title, selected = order == sortOrder) { onPickSort(order); back() }
                    }
                }
                MenuPage.SLEEP -> SubList(str(R.string.stop_after), back) {
                    val picked = if (state.sleepAt > 0L) state.sleepMinutes else 0
                    sleepOptions.forEach { minutes ->
                        OptionRow(
                            text = if (minutes == 0) str(R.string.off) else plural(R.plurals.n_minutes, minutes, minutes),
                            selected = minutes == picked,
                        ) { actions.onPickSleep(minutes); back() }
                    }
                }
                MenuPage.LIKES -> SubList(str(R.string.likes_row), back) {
                    // Seçince liste kapanırken "9 → 8" yazısı değişmesin
                    val likes = remember { state.likes.coerceAtLeast(1) }
                    SheetRow(str(R.string.like_remove_one), value = "${formatCount(likes)} → ${formatCount(likes - 1)}") { actions.onRemoveOneLike(); back() }
                    // Tek beğeni varsa üstteki satır zaten hepsini kaldırır
                    if (likes > 1) SheetRow(str(R.string.like_remove_all)) { actions.onClearLikes(); back() }
                }
            }
        },
    )
}

@Composable
private fun ColumnScope.MainRows(
    state: PlayerMenuState,
    actions: ReelActions,
    sortOrder: SortOrder?,
    overflow: List<RailAction>,
    enabled: Boolean,
    onPage: (MenuPage?) -> Unit,
    /** Menüyü kapatıp işi yapar */
    run: (() -> Unit) -> () -> Unit,
) {
    val isPhoto = state.isPhoto
    val sheetWidth = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }.coerceAtMost(SHEET_MAX_WIDTH) - 32.dp
    val tileTexts = buildList {
        if (MediaActions.favoritesSupported) add(str(R.string.fav_label))
        if (isPhoto) {
            add(str(R.string.add_to_list))
            add(str(R.string.info_label))
        } else {
            add(str(R.string.muted_label))
            add(str(R.string.boost_label))
            if (state.pipSupported) add(str(R.string.pip_label))
        }
    }
    val tileStyle = fitWords(tileTexts, TileStyle, (sheetWidth - 6.dp * (tileTexts.size - 1)) / tileTexts.size - 8.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 8.dp)
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (MediaActions.favoritesSupported) {
            ToggleTile(if (state.favorite) R.drawable.ic_star else R.drawable.ic_star_outline, str(R.string.fav_label), tileStyle, state.favorite, enabled, actions.onToggleFavorite)
        }
        if (isPhoto) {
            // Fotoğrafta ses, uyku, kırpma yok: kalan iki iş de kutu olur
            ActionTile(R.drawable.ic_list_add, str(R.string.add_to_list), tileStyle, enabled, onClick = run(actions.onAddToList))
            ActionTile(R.drawable.ic_info, str(R.string.info_label), tileStyle, enabled, onClick = run(actions.onInfo))
        } else {
            ToggleTile(if (state.muted) R.drawable.ic_volume_off else R.drawable.ic_volume_on, str(R.string.muted_label), tileStyle, state.muted, enabled, actions.onToggleMute)
            ToggleTile(R.drawable.ic_boost, str(R.string.boost_label), tileStyle, state.boost > 0f, enabled, actions.onToggleBoost)
            if (state.pipSupported) ActionTile(R.drawable.ic_pip, str(R.string.pip_label), tileStyle, enabled, clickLabel = str(R.string.pip_play), onClick = run(actions.onPip))
        }
    }
    // Sütuna sığmayan düğmeler, sütundaki sırayla
    overflow.forEach { action ->
        when (action) {
            RailAction.SPEED -> SheetRow(str(R.string.playback_speed), R.drawable.ic_speed, formatSpeed(state.speed), active = state.speed != 1f, enabled = enabled) { onPage(MenuPage.SPEED) }
            RailAction.LOCK -> SheetRow(str(R.string.lock_screen), R.drawable.ic_lock, enabled = enabled, onClick = run(actions.onLock))
            RailAction.SHARE -> SheetRow(str(R.string.share), R.drawable.ic_share, enabled = enabled, onClick = run(actions.onShare))
            // Sil ve Beğen sütundan hiç düşmez
            RailAction.DELETE, RailAction.LIKE -> Unit
        }
    }
    if (sortOrder != null) {
        val icon = when (sortOrder) {
            SortOrder.FOR_YOU -> R.drawable.ic_for_you
            SortOrder.SHUFFLE -> R.drawable.ic_shuffle
            else -> R.drawable.ic_sort
        }
        SheetRow(str(R.string.sort_by), icon, sortOrder.title, enabled = enabled) { onPage(MenuPage.SORT) }
    }
    if (state.likes > 0) {
        SheetRow(str(R.string.likes_row), R.drawable.ic_heart_outline, formatCount(state.likes), enabled = enabled) { onPage(MenuPage.LIKES) }
    }
    if (!isPhoto) {
        val asleep = state.sleepAt > 0L
        SheetRow(
            str(R.string.sleep_timer),
            R.drawable.ic_timer,
            if (asleep) str(R.string.sleep_left_short, sleepMinutesLeft(state.sleepAt, SystemClock.elapsedRealtime())) else str(R.string.off),
            active = asleep,
            enabled = enabled,
        ) { onPage(MenuPage.SLEEP) }
        // A ve B noktası videoya bakarak seçilir: işaretleyince menü kapanır, kapatınca açık kalır
        val turnsOff = state.abLoop?.second != null
        SheetRow(
            str(R.string.ab_row),
            R.drawable.ic_repeat,
            abLoopText(state.abLoop),
            active = state.abLoop != null,
            enabled = enabled,
            onClick = if (turnsOff) actions.onAbLoop else run(actions.onAbLoop),
        )
        val jobs = buildList {
            add(Job(R.drawable.ic_list_add, str(R.string.add_to_list), actions.onAddToList))
            if (videoEditSupported) add(Job(R.drawable.ic_cut, str(R.string.trim_compress), actions.onTrim))
            if (frameSaveSupported) add(Job(R.drawable.ic_camera, str(R.string.save_frame_short), actions.onSaveFrame))
            add(Job(R.drawable.ic_info, str(R.string.video_info), actions.onInfo))
        }
        val jobStyle = fitWords(jobs.map { it.text }, MakaraType.Label, (sheetWidth - 8.dp) / 2 - 62.dp)
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            jobs.chunked(2).forEach { pair ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { job -> JobTile(job, jobStyle, enabled, run(job.onClick), Modifier.weight(1f).fillMaxHeight()) }
                }
            }
        }
    }
    actions.onDeleteMode?.let { DeleteModeRow(enabled, run(it)) }
}

private class Job(@DrawableRes val icon: Int, val text: String, val onClick: () -> Unit)

private val TileShape = RoundedCornerShape(12.dp)
private val TileStyle = MakaraType.BodySmall.copy(fontWeight = FontWeight.SemiBold, lineHeight = 16.sp)

/** Aç/kapa kutusu: açıkken kehribar; dokununca menü açık kalır */
@Composable
private fun RowScope.ToggleTile(@DrawableRes icon: Int, text: String, style: TextStyle, on: Boolean, enabled: Boolean, onToggle: () -> Unit) {
    TileContent(
        icon, text, style, if (on) Makara.OnAmber else Makara.Cream,
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(TileShape)
            .background(if (on) Makara.Amber else Makara.SurfaceHigh)
            .toggleable(value = on, enabled = enabled, role = Role.Switch) { onToggle() },
    )
}

@Composable
private fun RowScope.ActionTile(@DrawableRes icon: Int, text: String, style: TextStyle, enabled: Boolean, clickLabel: String? = null, onClick: () -> Unit) {
    TileContent(
        icon, text, style, Makara.Cream,
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(TileShape)
            .background(Makara.SurfaceHigh)
            .clickable(enabled = enabled, onClickLabel = clickLabel, role = Role.Button, onClick = onClick),
    )
}

@Composable
private fun TileContent(@DrawableRes icon: Int, text: String, style: TextStyle, color: Color, modifier: Modifier) {
    Column(
        modifier.heightIn(min = 66.dp).padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        Text(text, style = style, color = color, textAlign = TextAlign.Center)
    }
}

/** 46 dp satır: simge, ad, sağda durum (bir şey açıksa kehribar) */
@Composable
private fun SheetRow(
    text: String,
    @DrawableRes icon: Int? = null,
    value: String? = null,
    active: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, tint = if (active) Makara.Amber else Makara.Cream, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
        }
        Text(text, style = MakaraType.Body, color = Makara.Cream, modifier = Modifier.weight(1f))
        if (value != null) {
            Spacer(Modifier.width(12.dp))
            Text(
                value,
                style = if (active) MakaraType.Label else MakaraType.Label.copy(fontWeight = FontWeight.Normal),
                color = if (active) Makara.Amber else Makara.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun JobTile(job: Job, style: TextStyle, enabled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Row(
        modifier
            .heightIn(min = 52.dp)
            .clip(TileShape)
            .background(Makara.SurfaceHigh)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(job.icon), contentDescription = null, tint = Makara.Cream, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(job.text, style = style, color = Makara.Cream)
    }
}

/** Kırmızı yalnızca simgenin zemininde: #B3261E koyu zeminde yazı olarak okunmuyor */
@Composable
private fun DeleteModeRow(enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(28.dp).background(Makara.Error, MakaraShape.Tile), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null, tint = Makara.OnError, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(11.dp))
        Text(str(R.string.delete_mode), style = MakaraType.Title, color = Makara.Cream)
    }
}

/** Alt liste: geri oku + başlık, ince çizgi, seçenekler */
@Composable
private fun SubList(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClickLabel = str(R.string.back), role = Role.Button, onClick = onBack)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = null, tint = Makara.Cream, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(title, style = MakaraType.Title, color = Makara.Cream)
    }
    Spacer(Modifier.padding(horizontal = 16.dp).padding(bottom = 6.dp).fillMaxWidth().height(1.dp).background(Makara.Outline))
    content()
}

@Composable
private fun OptionRow(text: String, selected: Boolean, onClick: () -> Unit) {
    val color = if (selected) Makara.Amber else Makara.Cream
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = if (selected) MakaraType.Title else MakaraType.Body, color = color, modifier = Modifier.weight(1f))
        if (selected) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
    }
}

/** Sağ sütundaki hız düğmesinin listesi */
@Composable
internal fun SpeedMenu(expanded: Boolean, onDismiss: () -> Unit, current: Float, onPick: (Float) -> Unit) {
    val speed = current
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        Text(
            str(R.string.playback_speed),
            color = appColors.textSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        speedOptions.forEach { option ->
            DropdownMenuItem(
                text = {
                    Text(
                        if (option == 1f) str(R.string.speed_normal, formatSpeed(option)) else formatSpeed(option),
                        fontWeight = if (option == speed) FontWeight.Bold else FontWeight.Normal,
                        color = if (option == speed) Makara.Amber else appColors.textPrimary,
                    )
                },
                onClick = {
                    onDismiss()
                    onPick(option)
                },
            )
        }
    }
}

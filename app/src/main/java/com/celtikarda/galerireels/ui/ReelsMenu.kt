package com.celtikarda.galerireels.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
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
    val pipSupported: Boolean,
    val abLoop: Pair<Long, Long?>?,
    val autoNext: Boolean,
)

private val speedOptions = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

private val sleepOptions = listOf(0, 15, 30, 45, 60, 90)

/**
 * Üst çubuktaki ⋮ menüsü: sütuna sığmayan düğmeler, silme modu, favoriler, listeler, sıralama,
 * sessiz, ses yükseltme, uyku, PiP, A-B, kırp, kare, bitince, bilgi.
 */
@Composable
internal fun PlayerMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    state: PlayerMenuState,
    actions: ReelActions,
    onOpenSpeed: () -> Unit,
    onOpenSleep: () -> Unit,
    /** Geçerli sıra; null ise "Sırala" satırı yok (silme modunda) */
    sortOrder: SortOrder?,
    onPickSort: (SortOrder) -> Unit,
    /** Sağ sütuna sığmayan düğmeler: menünün başına eklenir */
    overflow: List<RailAction>,
) {
    val isPhoto = state.isPhoto
    val favorite = state.favorite
    val likes = state.likes
    val muted = state.muted
    val boost = state.boost
    val speed = state.speed
    val sleepAt = state.sleepAt
    val pipSupported = state.pipSupported
    val abLoop = state.abLoop
    val autoNext = state.autoNext
    val onDeleteMode = actions.onDeleteMode
    var sortMenuOpen by remember { mutableStateOf(false) }
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        // Sütuna sığmayan düğmeler en üstte, sütundaki sırayla
        overflow.forEach { action ->
            when (action) {
                RailAction.SPEED -> SpeedItem(speed) {
                    onDismiss()
                    onOpenSpeed()
                }
                RailAction.LOCK -> DropdownMenuItem(
                    text = { Text(str(R.string.lock_screen)) },
                    leadingIcon = {
                        Icon(painterResource(R.drawable.ic_lock), contentDescription = null, tint = appColors.textPrimary)
                    },
                    onClick = {
                        onDismiss()
                        actions.onLock()
                    },
                )
                RailAction.SHARE -> DropdownMenuItem(
                    text = { Text(str(R.string.share)) },
                    leadingIcon = {
                        Icon(painterResource(R.drawable.ic_send), contentDescription = null, tint = appColors.textPrimary)
                    },
                    onClick = {
                        onDismiss()
                        actions.onShare()
                    },
                )
                // Sil ve Beğen sütundan hiç düşmez
                RailAction.DELETE, RailAction.LIKE -> Unit
            }
        }
        // Silme modu: menüye gömülüp unutulmasın diye üstte
        if (onDeleteMode != null) {
            DropdownMenuItem(
                text = { Text(str(R.string.delete_mode), color = DeleteRed, fontWeight = FontWeight.SemiBold) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_delete), contentDescription = null, tint = DeleteRed) },
                onClick = {
                    onDismiss()
                    onDeleteMode()
                },
            )
        }
        if (MediaActions.favoritesSupported) {
            DropdownMenuItem(
                text = { Text(str(if (favorite) R.string.fav_remove else R.string.fav_add)) },
                leadingIcon = {
                    Icon(
                        painterResource(if (favorite) R.drawable.ic_star else R.drawable.ic_star_outline),
                        contentDescription = null,
                        tint = if (favorite) FavoriteYellow else appColors.textPrimary,
                    )
                },
                onClick = {
                    onDismiss()
                    actions.onToggleFavorite()
                },
            )
        }
        DropdownMenuItem(
            text = { Text(str(R.string.add_to_list)) },
            leadingIcon = {
                Icon(painterResource(R.drawable.ic_tab_lists), contentDescription = null, tint = appColors.textPrimary)
            },
            onClick = {
                onDismiss()
                actions.onAddToList()
            },
        )
        if (sortOrder != null) {
            // Sıra listesi ikinci bir menüde açılır (karışık, en yeni, en eski, en büyük, en uzun, en çok izlenen)
            DropdownMenuItem(
                text = { Text(str(R.string.sort_by_current, sortOrder.title)) },
                leadingIcon = {
                    Icon(
                        painterResource(if (sortOrder == SortOrder.SHUFFLE) R.drawable.ic_shuffle else R.drawable.ic_sort),
                        contentDescription = null,
                        tint = appColors.textPrimary,
                    )
                },
                trailingIcon = { Text("›", color = appColors.textSecondary, fontSize = 18.sp) },
                onClick = {
                    onDismiss()
                    sortMenuOpen = true
                },
            )
        }
        if (likes > 0) {
            LikeRemovalItems(
                likes = likes,
                onRemoveOne = actions.onRemoveOneLike,
                onClear = actions.onClearLikes,
                close = onDismiss,
            )
        }
        if (!isPhoto) {
            DropdownMenuItem(
                text = { Text(str(if (muted) R.string.unmute_action else R.string.mute_action)) },
                leadingIcon = {
                    Icon(
                        painterResource(if (muted) R.drawable.ic_volume_off else R.drawable.ic_volume_on),
                        contentDescription = null,
                        tint = appColors.textPrimary,
                    )
                },
                onClick = {
                    onDismiss()
                    actions.onToggleMute()
                },
            )
            DropdownMenuItem(
                text = { Text(str(if (boost > 0f) R.string.normal_volume else R.string.boost_volume)) },
                leadingIcon = {
                    Icon(
                        painterResource(R.drawable.ic_volume_on),
                        contentDescription = null,
                        tint = if (boost > 0f) FavoriteYellow else appColors.textPrimary,
                    )
                },
                onClick = {
                    onDismiss()
                    actions.onToggleBoost()
                },
            )
            // Sağ sütunda hız düğmesi olana kadar burada da durur; sütundan düştüyse yukarıda zaten var
            if (RailAction.SPEED !in overflow) {
                SpeedItem(speed) {
                    onDismiss()
                    onOpenSpeed()
                }
            }
            DropdownMenuItem(
                text = {
                    val left = ((sleepAt - SystemClock.elapsedRealtime()) / 60_000L + 1).coerceAtLeast(1)
                    Text(if (sleepAt > 0L) str(R.string.sleep_left, left) else str(R.string.sleep_timer))
                },
                leadingIcon = {
                    Icon(
                        painterResource(R.drawable.ic_timer),
                        contentDescription = null,
                        tint = if (sleepAt > 0L) FavoriteYellow else appColors.textPrimary,
                    )
                },
                onClick = {
                    onDismiss()
                    onOpenSleep()
                },
            )
            if (pipSupported) {
                DropdownMenuItem(
                    text = { Text(str(R.string.pip_play)) },
                    leadingIcon = {
                        Icon(painterResource(R.drawable.ic_pip), contentDescription = null, tint = appColors.textPrimary)
                    },
                    onClick = {
                        onDismiss()
                        actions.onPip()
                    },
                )
            }
            DropdownMenuItem(
                text = {
                    Text(
                        when {
                            abLoop == null -> str(R.string.ab_mark_a)
                            abLoop.second == null -> str(R.string.ab_mark_b)
                            else -> str(R.string.ab_turn_off)
                        }
                    )
                },
                leadingIcon = {
                    Icon(
                        painterResource(R.drawable.ic_repeat),
                        contentDescription = null,
                        tint = if (abLoop != null) FavoriteYellow else appColors.textPrimary,
                    )
                },
                onClick = {
                    onDismiss()
                    actions.onAbLoop()
                },
            )
            if (videoEditSupported) {
                DropdownMenuItem(
                    text = { Text(str(R.string.trim_compress)) },
                    leadingIcon = {
                        Icon(painterResource(R.drawable.ic_cut), contentDescription = null, tint = appColors.textPrimary)
                    },
                    onClick = {
                        onDismiss()
                        actions.onTrim()
                    },
                )
            }
            if (frameSaveSupported) {
                DropdownMenuItem(
                    text = { Text(str(R.string.save_frame)) },
                    leadingIcon = {
                        Icon(painterResource(R.drawable.ic_camera), contentDescription = null, tint = appColors.textPrimary)
                    },
                    onClick = {
                        onDismiss()
                        actions.onSaveFrame()
                    },
                )
            }
        }
        // Video bitince: sıradakine geç / başa sar (Ayarlar'daki ile aynı ayar); menü açık kalır, yeni durum görünür
        DropdownMenuItem(
            text = {
                Text(str(R.string.when_ends_menu, str(if (autoNext) R.string.when_ends_next_short else R.string.when_ends_replay_short)))
            },
            leadingIcon = {
                Icon(
                    painterResource(if (autoNext) R.drawable.ic_skip_next else R.drawable.ic_repeat),
                    contentDescription = null,
                    tint = appColors.textPrimary,
                )
            },
            onClick = actions.onToggleAutoNext,
        )
        DropdownMenuItem(
            text = { Text(str(if (isPhoto) R.string.photo_info else R.string.video_info)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_info), contentDescription = null, tint = appColors.textPrimary) },
            onClick = {
                onDismiss()
                actions.onInfo()
            },
        )
    }
    if (sortOrder != null) {
        DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
            Text(
                str(R.string.sort_by),
                color = appColors.textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            SortOrder.entries.forEach { order ->
                val selected = order == sortOrder
                DropdownMenuItem(
                    text = {
                        Text(
                            order.title,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) FavoriteYellow else appColors.textPrimary,
                        )
                    },
                    trailingIcon = if (selected) {
                        { Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = FavoriteYellow) }
                    } else null,
                    onClick = {
                        sortMenuOpen = false
                        onPickSort(order)
                    },
                )
            }
        }
    }
}

@Composable
private fun SpeedItem(speed: Float, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(str(R.string.speed_x, formatSpeed(speed))) },
        leadingIcon = {
            Icon(
                painterResource(R.drawable.ic_speed),
                contentDescription = null,
                tint = if (speed != 1f) FavoriteYellow else appColors.textPrimary,
            )
        },
        onClick = onClick,
    )
}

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
                        color = if (option == speed) FavoriteYellow else appColors.textPrimary,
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

@Composable
internal fun SleepMenu(expanded: Boolean, onDismiss: () -> Unit, onPick: (minutes: Int) -> Unit, sleepAt: Long = 0L) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        Text(
            str(R.string.stop_after),
            color = appColors.textSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        sleepOptions.forEach { minutes ->
            DropdownMenuItem(
                text = {
                    Text(
                        if (minutes == 0) str(R.string.off) else plural(R.plurals.n_minutes, minutes, minutes),
                        color = if (minutes == 0 && sleepAt == 0L) FavoriteYellow else appColors.textPrimary,
                    )
                },
                onClick = {
                    onDismiss()
                    onPick(minutes)
                },
            )
        }
    }
}

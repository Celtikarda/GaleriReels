package com.celtikarda.galerireels.ui

import com.celtikarda.galerireels.plural
import com.celtikarda.galerireels.str
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.celtikarda.galerireels.DecoderCheck
import com.celtikarda.galerireels.R
import com.celtikarda.galerireels.VideoItem

@Composable
internal fun VideoInfoDialog(item: VideoItem, views: Int, likes: Int, favorite: Boolean, onDismiss: () -> Unit) {
    val engine = when (DecoderCheck.decision(item.id)) {
        true -> str(R.string.vlc_decoding)
        false -> str(R.string.phone_decoder)
        null -> "—"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(str(R.string.ok)) } },
        title = { Text(str(if (item.isPhoto) R.string.photo_info else R.string.video_info)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                InfoRow(str(R.string.name_label), item.name)
                InfoRow(str(R.string.folder), item.albumPath.ifEmpty { "—" })
                InfoRow(str(R.string.size), formatSize(item.sizeBytes))
                if (item.width > 0) InfoRow(str(R.string.resolution), "${item.width} × ${item.height}")
                if (!item.isPhoto) InfoRow(str(R.string.duration), formatDuration(item.durationMs))
                InfoRow(str(R.string.date), if (item.dateMillis > 0) formatDate(item.dateMillis) else "—")
                InfoRow(str(if (item.isPhoto) R.string.views_photo else R.string.views_video), plural(R.plurals.n_times, views, formatCount(views)))
                InfoRow(str(R.string.likes_label), if (likes > 0) plural(R.plurals.n_times, likes, formatCount(likes)) else "—")
                InfoRow(str(R.string.favorite), str(if (favorite) R.string.yes else R.string.no))
                if (!item.isPhoto) InfoRow(str(R.string.player), engine)
            }
        },
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row {
        Text(label, color = appColors.textSecondary, fontSize = 14.sp, modifier = Modifier.width(92.dp))
        Text(value, color = appColors.textPrimary, fontSize = 14.sp)
    }
}

/** Kalbe basılı tutunca ve üç nokta menüsünde: beğenileri geri alma seçenekleri */
@Composable
internal fun LikeRemovalItems(likes: Int, onRemoveOne: () -> Unit, onClear: () -> Unit, close: () -> Unit) {
    val icon = @Composable {
        Icon(painterResource(R.drawable.ic_heart_outline), contentDescription = null, tint = appColors.textPrimary)
    }
    DropdownMenuItem(
        text = { Text(str(R.string.undo_one_like, formatCount(likes), formatCount(likes - 1))) },
        leadingIcon = icon,
        onClick = {
            close()
            onRemoveOne()
        },
    )
    // Tek beğeni varsa üstteki seçenek zaten hepsini kaldırır
    if (likes > 1) {
        DropdownMenuItem(
            text = { Text(str(R.string.remove_all_likes)) },
            leadingIcon = icon,
            onClick = {
                close()
                onClear()
            },
        )
    }
}

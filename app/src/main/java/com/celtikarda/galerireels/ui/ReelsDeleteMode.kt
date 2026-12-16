package com.celtikarda.galerireels.ui

import com.celtikarda.galerireels.plural
import com.celtikarda.galerireels.str
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.celtikarda.galerireels.R
import com.celtikarda.galerireels.DeleteFilter

/** Sola kaydırılan videonun arkasından görünen kırmızı "Sil" zemini */
@Composable
internal fun DeleteBackdrop() {
    Box(Modifier.fillMaxSize().background(Makara.Error), contentAlignment = Alignment.CenterEnd) {
        Column(Modifier.padding(end = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null, tint = Makara.Cream, modifier = Modifier.size(44.dp))
            Spacer(Modifier.height(6.dp))
            Text(str(R.string.delete), color = Makara.Cream, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** Silme modunda üstte: kırmızı şerit (ne yapıldığı + çıkış düğmesi) ve filtre çipleri */
@Composable
internal fun DeleteModeHeader(filter: DeleteFilter?, onPickFilter: (DeleteFilter) -> Unit, onExit: () -> Unit, modifier: Modifier) {
    Column(modifier.padding(horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(Makara.Error)
                .padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null, tint = Makara.Cream, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(str(R.string.delete_mode), color = Makara.Cream, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(" · " + str(R.string.delete_mode_hint), color = Makara.Cream.copy(alpha = 0.85f), fontSize = 13.sp)
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClickLabel = str(R.string.delete_mode_exit), onClick = onExit),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = null, tint = Makara.Cream, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DeleteFilter.entries.forEach { f ->
                val selected = f == filter
                Text(
                    str(f.titleRes),
                    color = if (selected) Makara.Black else Makara.Cream,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) Makara.Cream else Makara.Black.copy(alpha = 0.6f))
                        .border(1.dp, Makara.Cream.copy(alpha = if (selected) 0f else 0.35f), RoundedCornerShape(50))
                        .clickable { onPickFilter(f) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

/** Temizlikte üstte: kaç video işaretli, ne kadar yer açılacak; Geri al / Sil */
@Composable
internal fun CleanupBar(count: Int, bytes: Long, onUndo: () -> Unit, onDelete: () -> Unit, modifier: Modifier) {
    Row(
        modifier
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(50))
            .background(Makara.Black.copy(alpha = 0.75f))
            .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_delete), contentDescription = null, tint = Makara.Cream, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(plural(R.plurals.n_videos, count, formatCount(count)) + " · " + formatSize(bytes), color = Makara.Cream, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(4.dp))
        TextButton(onClick = onUndo) { Text(str(R.string.undo), color = Makara.Cream.copy(alpha = 0.8f)) }
        Button(onClick = onDelete, colors = ButtonDefaults.buttonColors(containerColor = Makara.Error, contentColor = Makara.Cream)) {
            Text(str(R.string.delete))
        }
    }
}

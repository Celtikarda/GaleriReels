package com.celtikarda.galerireels.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.celtikarda.galerireels.R
import com.celtikarda.galerireels.VideoItem
import com.celtikarda.galerireels.VideoThumb
import com.celtikarda.galerireels.YearRecap
import com.celtikarda.galerireels.str

/**
 * Yıl sonu kutusu (20 Aralık–15 Ocak), ana ekranda ve Sen sekmesinde: üstte kart sayısı kadar parça,
 * sağda yılın en çok izlenen üç karesi. Dokununca yıl özeti açılır.
 */
@Composable
internal fun YearRecapTile(recap: YearRecap, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(MakaraShape.Default)
            .background(Makara.SurfaceHigh)
            .border(1.dp, Makara.Amber, MakaraShape.Default)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(cardsFor(recap).size) { i ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(MakaraShape.Frame)
                        .background(if (i == 0) Makara.Amber else Makara.Muted.copy(alpha = 0.4f))
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(str(R.string.year_recap_title, recap.year).upper(), style = MakaraType.Display, color = Makara.Amber)
                Spacer(Modifier.height(4.dp))
                Text(str(R.string.yr_tile_detail), style = MakaraType.BodySmall, color = Makara.CreamSoft)
            }
            if (recap.top.isNotEmpty()) {
                Spacer(Modifier.width(10.dp))
                TopFan(recap.top.take(3).map { it.video })
            }
        }
    }
}

/** En çok izlenenler yelpaze gibi: birinci ortada ve önde, diğerleri iki yanda hafif eğik */
@Composable
private fun TopFan(videos: List<VideoItem>) {
    Box(Modifier.size(width = 100.dp, height = 70.dp)) {
        videos.getOrNull(1)?.let { FanFrame(it, Modifier.offset(x = 3.dp, y = 6.dp).rotate(-8f)) }
        videos.getOrNull(2)?.let { FanFrame(it, Modifier.offset(x = 55.dp, y = 6.dp).rotate(8f)) }
        videos.firstOrNull()?.let { FanFrame(it, Modifier.offset(x = 29.dp)) }
    }
}

@Composable
private fun FanFrame(video: VideoItem, modifier: Modifier) {
    AsyncImage(
        model = VideoThumb(video.uri, 320),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(width = 42.dp, height = 60.dp)
            .background(Makara.SurfaceHigh, MakaraShape.Frame)
            .padding(2.dp)
            .clip(MakaraShape.Frame)
            .background(Makara.Surface),
    )
}

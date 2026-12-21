package com.celtikarda.galerireels.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.celtikarda.galerireels.GalleryViewModel
import com.celtikarda.galerireels.R
import com.celtikarda.galerireels.YearRecap
import com.celtikarda.galerireels.str

/** Yıl özetinin kartları; az veride bazıları atlanır */
internal enum class YearCard { OPEN, MONTHS, TOP, DAYS, TYPE, SHARE }

internal fun cardsFor(recap: YearRecap): List<YearCard> = YearCard.entries.filter { card ->
    when (card) {
        YearCard.MONTHS -> recap.months.size >= 2
        YearCard.TOP -> recap.top.isNotEmpty()
        else -> true
    }
}

private const val CARD_MS = 5000

/**
 * Yıl özeti: hikâye gibi kartlar. Her kart 5 sn; sağa dokun ileri, sola (ekranın üçte biri) geri,
 * basılı tut durdur. Son kart (paylaşma) kendiliğinden geçmez.
 */
@Composable
fun YearRecapScreen(vm: GalleryViewModel, year: Int, onBack: () -> Unit) {
    val recap = remember(year, vm.stats.historyRevision, vm.videoCount) { vm.yearRecap(year) }
    val cards = remember(recap) { cardsFor(recap) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    if (index > cards.lastIndex) index = cards.lastIndex
    var paused by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    val card = cards[index]

    LaunchedEffect(index) { progress.snapTo(0f) }
    LaunchedEffect(index, paused) {
        if (card == YearCard.SHARE) { progress.snapTo(1f); return@LaunchedEffect }
        if (paused) return@LaunchedEffect
        val left = ((1f - progress.value) * CARD_MS).toInt().coerceAtLeast(1)
        progress.animateTo(1f, tween(left, easing = LinearEasing))
        if (index < cards.lastIndex) index++
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Makara.Black)
            .pointerInput(cards.size) {
                detectTapGestures(
                    onPress = {
                        paused = true
                        tryAwaitRelease()
                        paused = false
                    },
                    // Boş da olsa gerekli: yoksa uzun basıp bırakmak da dokunma sayılıp kartı geçirir
                    onLongPress = {},
                    onTap = { offset ->
                        if (offset.x < size.width / 3f) {
                            if (index > 0) index-- else index = 0
                        } else if (index < cards.lastIndex) {
                            index++
                        }
                    },
                )
            }
    ) {
        when (card) {
            YearCard.OPEN -> OpenCard(recap)
            YearCard.MONTHS -> MonthsCard(recap)
            YearCard.TOP -> TopCard(recap, paused = paused, onHold = { paused = it }, onOpen = { vm.openYearTop(recap, it) })
            YearCard.DAYS -> DaysCard(recap)
            YearCard.TYPE -> TypeCard(recap)
            YearCard.SHARE -> ShareCard(recap, onReplay = { index = 0 })
        }
        StoryBar(
            count = cards.size,
            index = index,
            progress = progress.value,
            onClose = onBack,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

/** Üstte parçalı ilerleme çubuğu ve kapatma düğmesi */
@Composable
private fun StoryBar(count: Int, index: Int, progress: Float, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 24.dp, end = 8.dp, top = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(count) { i ->
                val fill = when {
                    i < index -> 1f
                    i == index -> progress
                    else -> 0f
                }
                Box(
                    Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Makara.Outline)
                ) {
                    Box(Modifier.fillMaxWidth(fill).height(3.dp).background(Makara.Amber))
                }
            }
        }
        IconButton(onClick = onClose, modifier = Modifier.size(44.dp)) {
            Icon(painterResource(R.drawable.ic_close), contentDescription = str(R.string.yr_close), tint = Makara.Cream)
        }
    }
}

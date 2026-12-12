package com.celtikarda.galerireels.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.celtikarda.galerireels.R
import com.celtikarda.galerireels.str
import kotlinx.coroutines.launch

/** Tanıtım kartının çizimi: hangi hareketi gösterdiği */
internal enum class TutorialArt { SWIPE, TAP, GROW }

internal data class TutorialCard(
    val number: String,
    @StringRes val title: Int,
    @StringRes val body: Int,
    val art: TutorialArt,
)

/** İlk açılışta gösterilen 3 kart (DESIGN.md › Tanıtım) */
internal val tutorialCards = listOf(
    TutorialCard("0001", R.string.tutorial_1_title, R.string.tutorial_1_body, TutorialArt.SWIPE),
    TutorialCard("0002", R.string.tutorial_2_title, R.string.tutorial_2_body, TutorialArt.TAP),
    TutorialCard("0003", R.string.tutorial_3_title, R.string.tutorial_3_body, TutorialArt.GROW),
)

/** Çizimdeki telefon çerçevesi ve video karolarının tonları (yalnız bu ekranda) */
private val PhoneEdge = Color(0xFF5A4C40)
private val TileWarm = Color(0xFF5A3E2B)
private val TileCool = Color(0xFF3F4A4F)

/**
 * Uygulamayı ilk kez açana kısa tanıtım. Her kartta "Geç", son kartta "Başla"; geri tuşu da geçer.
 * Ayarlar'dan tekrar açılabilir.
 */
@Composable
fun TutorialScreen(onDone: () -> Unit) {
    val pager = rememberPagerState { tutorialCards.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == tutorialCards.lastIndex
    BackHandler { onDone() }

    Column(
        Modifier
            .fillMaxSize()
            .background(Makara.Black)
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = Makara.Amber)) { append(tutorialCards[pager.currentPage].number) }
                    append(" / " + tutorialCards.last().number)
                },
                style = MakaraType.Counter,
                color = Makara.Cream,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onDone) {
                Text(str(R.string.tutorial_skip), style = MakaraType.Label, color = Makara.CreamSoft)
            }
        }

        HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { page ->
            val card = tutorialCards[page]
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(16.dp))
                TutorialArtBox(card.art)
                Spacer(Modifier.height(26.dp))
                Text(str(card.title), style = MakaraType.DisplayLarge, color = Makara.Cream)
                Spacer(Modifier.height(10.dp))
                Text(str(card.body), style = MakaraType.Body, color = Makara.CreamSoft)
                Spacer(Modifier.height(16.dp))
            }
        }

        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                tutorialCards.indices.forEach { i ->
                    val active = i == pager.currentPage
                    Box(
                        Modifier
                            .size(width = if (active) 22.dp else 8.dp, height = 8.dp)
                            .background(if (active) Makara.Amber else Makara.Outline, RoundedCornerShape(4.dp)),
                    )
                }
            }
            Button(
                onClick = { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                colors = ButtonDefaults.buttonColors(containerColor = Makara.Amber, contentColor = Makara.OnAmber),
                shape = CircleShape,
                modifier = Modifier.height(52.dp),
            ) {
                Text(str(if (last) R.string.tutorial_start else R.string.tutorial_next), style = MakaraType.Label)
            }
        }
    }
}

/** Film karesi gibi kutu: üstte ve altta delik sırası, ortada telefon ve hareket işareti */
@Composable
private fun TutorialArtBox(art: TutorialArt) {
    Column(Modifier.fillMaxWidth().background(Makara.Surface, MakaraShape.Tile).padding(vertical = 12.dp)) {
        Perforations()
        Box(
            Modifier.fillMaxWidth().height(280.dp).padding(horizontal = 12.dp).padding(vertical = 10.dp).background(Makara.SurfaceHigh),
            contentAlignment = Alignment.Center,
        ) {
            Phone(art)
            when (art) {
                TutorialArt.SWIPE -> SwipeMark()
                TutorialArt.TAP -> TapMarks()
                TutorialArt.GROW -> Unit
            }
        }
        Perforations()
    }
}

@Composable
private fun Perforations() {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        repeat(12) { Box(Modifier.size(width = 12.dp, height = 8.dp).background(Makara.Black, RoundedCornerShape(2.dp))) }
    }
}

@Composable
private fun Phone(art: TutorialArt) {
    Box(
        Modifier
            .size(width = 120.dp, height = 232.dp)
            .border(3.dp, PhoneEdge, RoundedCornerShape(22.dp))
            .background(Makara.Black, RoundedCornerShape(22.dp))
            .padding(9.dp),
    ) {
        if (art == TutorialArt.GROW) {
            // Çok izlenen büyük karo + sayacı, az izlenenler küçük
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.fillMaxWidth().height(132.dp).background(TileWarm, RoundedCornerShape(13.dp))) {
                    Text("12×", style = MakaraType.Counter, color = Makara.Amber, modifier = Modifier.padding(8.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.weight(1f).height(72.dp).background(TileCool, RoundedCornerShape(10.dp)))
                    Box(Modifier.weight(1f).height(72.dp).background(TileCool, RoundedCornerShape(10.dp)))
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.fillMaxWidth().height(104.dp).background(TileWarm, RoundedCornerShape(13.dp)))
                Box(Modifier.fillMaxWidth().height(104.dp).background(TileCool, RoundedCornerShape(13.dp)))
            }
        }
    }
}

/** Yukarı ok + parmak izi */
@Composable
private fun BoxScope.SwipeMark() {
    Column(Modifier.align(Alignment.Center).offset(y = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(width = 32.dp, height = 48.dp)) {
            val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            val x = size.width / 2
            val top = 4.dp.toPx()
            val path = Path().apply {
                moveTo(x, size.height - 2.dp.toPx()); lineTo(x, top)
                moveTo(x - 10.dp.toPx(), top + 10.dp.toPx()); lineTo(x, top); lineTo(x + 10.dp.toPx(), top + 10.dp.toPx())
            }
            drawPath(path, Makara.Amber, style = stroke)
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.size(28.dp).background(Makara.Amber.copy(alpha = 0.9f), CircleShape))
    }
}

/** Ortada çift dokunma (kalp), sağ kenarda 2×, sol kenarda geri sarma */
@Composable
private fun BoxScope.TapMarks() {
    Box(
        Modifier.align(Alignment.Center).offset(y = (-12).dp).size(50.dp)
            .border(2.dp, Makara.Amber.copy(alpha = 0.5f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(32.dp).background(Makara.Amber, CircleShape), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_heart_filled), contentDescription = null, tint = Makara.OnAmber, modifier = Modifier.size(17.dp))
        }
    }
    Box(
        Modifier.align(Alignment.Center).offset(x = 33.dp, y = 62.dp).size(28.dp).background(Makara.Amber, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text("2×", style = MakaraType.CounterSmall, color = Makara.OnAmber)
    }
    Box(
        Modifier.align(Alignment.Center).offset(x = (-33).dp, y = 62.dp).size(28.dp).background(Makara.Amber.copy(alpha = 0.35f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(14.dp)) {
            val h = size.height
            val w = size.width / 2
            val path = Path().apply {
                moveTo(w, 0f); lineTo(0f, h / 2); lineTo(w, h); close()
                moveTo(size.width, 0f); lineTo(w, h / 2); lineTo(size.width, h); close()
            }
            drawPath(path, Makara.Cream)
        }
    }
}

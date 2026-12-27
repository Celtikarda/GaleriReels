package com.celtikarda.galerireels.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.celtikarda.galerireels.R
import com.celtikarda.galerireels.str

/** Ana ekranın alt menüsündeki sekmeler */
enum class HomeTab(@DrawableRes val icon: Int, @StringRes val label: Int) {
    REEL(R.drawable.ic_tab_reel, R.string.tab_reel),
    FLOW(R.drawable.ic_tab_flow, R.string.tab_flow),
    LISTS(R.drawable.ic_tab_lists, R.string.tab_lists),
    YOU(R.drawable.ic_tab_you, R.string.tab_you);
}

/** Akış bir sekme değil: dokununca tüm videolar oynatıcıda açılır, menü Makara'da kalır */
fun HomeTab.opensPlayer(): Boolean = this == HomeTab.FLOW

/** Alt menünün ölçüleri (dp): etkin sekme adıyla birlikte geniştir, diğerleri yalnız simge */
internal data class BarFit(val activeDp: Float, val idleDp: Float) {
    val totalDp: Float get() = 2 * BAR_EDGE + activeDp + (HomeTab.entries.size - 1) * idleDp

    /** Sekmenin sol kenarı; etkin olandan sonrakiler aradaki fark kadar sağa kayar */
    fun leftOf(index: Int, active: Int): Float = BAR_EDGE + index * idleDp + if (index > active) activeDp - idleDp else 0f
}

private const val BAR_EDGE = 8f
private const val ICON_LEFT = 17f
private const val LABEL_LEFT = 51f
private const val LABEL_END = 18f

/**
 * En uzun sekme adı ([labelDp]) sığacak kadar geniş; dar ekranda ([maxDp]) yer simgelerden alınır.
 * Genişlik sekmeye göre değişmez, yalnızca kutu kayar.
 */
internal fun fitBar(labelDp: Float, maxDp: Float): BarFit {
    val active = maxOf(130f, LABEL_LEFT + labelDp + LABEL_END)
    val idle = ((maxDp - 2 * BAR_EDGE - active) / (HomeTab.entries.size - 1)).coerceIn(44f, 58f)
    return BarFit(active, idle)
}

private val LabelStyle = MakaraType.Title

/** Yüzen alt menü: 64 dp hap, tek gölge; kehribar kutu seçilen sekmeye kayar, içinde sekmenin adı yazar */
@Composable
internal fun FloatingBottomBar(current: HomeTab, onSelect: (HomeTab) -> Unit, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    // Çok büyük yazı ayarında ad çubuğa sığsın diye en çok 1,3 kat büyür
    val labelStyle = remember(density) { LabelStyle.copy(fontSize = with(density) { (15.dp * fontScale.coerceAtMost(1.3f)).toSp() }, lineHeight = 1.3.em) }
    val names = HomeTab.entries.map { str(it.label) }
    val labelDp = remember(names, labelStyle) {
        with(density) { names.maxOf { measurer.measure(it, labelStyle, maxLines = 1).size.width }.toDp().value }
    }
    BoxWithConstraints(modifier.padding(horizontal = 12.dp)) {
        val fit = fitBar(labelDp, maxWidth.value)
        val shift = fit.activeDp - fit.idleDp
        // Sekme sırası sabit (soldan sağa): kutunun kayması da aynı eksende
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(
                Modifier
                    .size(width = fit.totalDp.dp, height = 64.dp)
                    .shadow(16.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Makara.SurfaceHigh)
                    // Simgelerin arasına dokununca arkadaki kare açılmasın
                    .pointerInput(Unit) { }
                    .selectableGroup(),
            ) {
                val boxLeft = animateFloatAsState(fit.leftOf(current.ordinal, current.ordinal), tween(320, easing = MakaraEase), label = "sekme kutusu")
                Spacer(
                    Modifier
                        .align(Alignment.CenterStart)
                        .graphicsLayer { translationX = boxLeft.value * density.density }
                        .size(width = fit.activeDp.dp, height = 48.dp)
                        .background(Makara.Amber, CircleShape)
                )
                HomeTab.entries.forEachIndexed { i, tab ->
                    val active = tab == current
                    val name = names[i]
                    val moved = animateFloatAsState(if (i > current.ordinal) shift else 0f, tween(320, easing = MakaraEase), label = "sekme yeri")
                    val lit = animateFloatAsState(if (active) 1f else 0f, tween(160), label = "sekme rengi")
                    val icon = painterResource(tab.icon)
                    Box(
                        Modifier
                            .align(Alignment.CenterStart)
                            .offset(x = (BAR_EDGE + i * fit.idleDp).dp)
                            .graphicsLayer { translationX = moved.value * density.density }
                            .size(width = (if (active) fit.activeDp else fit.idleDp).dp, height = 48.dp)
                            .clip(CircleShape)
                            .selectable(selected = active, role = Role.Tab) { onSelect(tab) }
                            .semantics { contentDescription = name },
                    ) {
                        // Simge yerinden oynamaz: dar sekmede ortada, geniş sekmede solda aynı yerde durur
                        Spacer(
                            Modifier
                                .align(Alignment.CenterStart)
                                .offset(x = (ICON_LEFT - (58f - fit.idleDp) / 2).dp)
                                .size(24.dp)
                                .drawBehind { with(icon) { draw(size, colorFilter = ColorFilter.tint(lerp(Makara.Muted, Makara.OnAmber, lit.value))) } }
                        )
                        if (active) {
                            Box(Modifier.padding(start = LABEL_LEFT.dp).fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                                Text(
                                    name,
                                    style = labelStyle,
                                    color = Makara.OnAmber,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier
                                        .graphicsLayer { alpha = lit.value }
                                        .clearAndSetSemantics { },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

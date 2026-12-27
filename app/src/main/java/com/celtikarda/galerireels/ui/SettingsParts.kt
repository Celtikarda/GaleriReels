package com.celtikarda.galerireels.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.celtikarda.galerireels.EdgeHoldAction
import com.celtikarda.galerireels.R
import com.celtikarda.galerireels.VideoItem
import com.celtikarda.galerireels.VideoThumb
import com.celtikarda.galerireels.str

/** Ayarlar ekranının parçaları: satırlar doğrudan zemin üstünde, kart ve düğme yığını yok */

/** Düğme ve anahtar kenarı: #3A302A koyu zeminde seçilmiyor */
private val ControlEdge = Color(0xFF5A4A3F)
private val SwitchOnTrack = Color(0xFF5B3F14)

/** Bölüm adı: Big Shoulders 24, büyük harf */
@Composable
internal fun SettingsHeading(text: String) {
    Text(
        text.upper(),
        style = MakaraType.Display.copy(fontSize = 24.sp, lineHeight = 26.sp),
        color = Makara.Cream,
        modifier = Modifier.padding(top = 36.dp, bottom = 12.dp).semantics { heading() },
    )
}

@Composable
internal fun SettingTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MakaraType.Title, color = Makara.Cream, modifier = modifier)
}

@Composable
internal fun SettingHint(text: String, modifier: Modifier = Modifier, color: Color = Makara.Muted) {
    Text(text, style = MakaraType.BodySmall, color = color, modifier = modifier)
}

/**
 * Yan yana yazılar, seçilenin altına kayan kehribar çizgi (ana ekrandaki medya seçicisiyle aynı).
 * Yazı büyütülünce sığmazsa satır yana kayar ve seçilen görünür kalır.
 */
@Composable
internal fun <T> UnderlineTabs(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    style: TextStyle = MakaraType.Title,
) {
    val places = remember { mutableStateMapOf<T, Offset>() }
    val target = places[selected]
    val left = target?.let { animateFloatAsState(it.x, tween(180, easing = MakaraEase), label = "seçim sol") }
    val width = target?.let { animateFloatAsState(it.y, tween(180, easing = MakaraEase), label = "seçim genişlik") }
    val scroll = rememberScrollState()
    LaunchedEffect(target, scroll.viewportSize) {
        if (target == null || scroll.viewportSize == 0) return@LaunchedEffect
        val end = (target.x + target.y).toInt()
        if (target.x < scroll.value) scroll.animateScrollTo(target.x.toInt())
        else if (end > scroll.value + scroll.viewportSize) scroll.animateScrollTo(end - scroll.viewportSize)
    }
    Row(
        modifier
            .horizontalScroll(scroll)
            .selectableGroup()
            .drawBehind {
                if (left == null || width == null) return@drawBehind
                val line = 3.dp.toPx()
                drawRoundRect(
                    color = Makara.Amber,
                    topLeft = Offset(left.value, size.height - line - 2.dp.toPx()),
                    size = Size(width.value, line),
                    cornerRadius = CornerRadius(line / 2),
                )
            },
        horizontalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        options.forEach { option ->
            val on = option == selected
            val color by animateColorAsState(if (on) Makara.Cream else Makara.Muted, tween(180), label = "seçim yazısı")
            Box(
                Modifier
                    .onPlaced { places[option] = Offset(it.positionInParent().x, it.size.width.toFloat()) }
                    .heightIn(min = 44.dp)
                    .clip(MakaraShape.Default)
                    .selectable(selected = on, role = Role.RadioButton) { onSelect(option) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label(option), style = style, color = color, maxLines = 1, softWrap = false)
            }
        }
    }
}

/** Ad + kısa açıklama, sağda anahtar; satırın tamamı dokunulur */
@Composable
internal fun SwitchRow(title: String, hint: String, checked: Boolean, warning: String? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            SettingTitle(title)
            SettingHint(hint)
            if (warning != null) SettingHint(warning, color = Makara.Amber)
        }
        Spacer(Modifier.width(16.dp))
        MakaraSwitch(checked)
    }
}

/** 48×28 anahtar; yalnızca topuz kayar, renkler çizim aşamasında değişir */
@Composable
private fun MakaraSwitch(checked: Boolean) {
    val on = animateFloatAsState(if (checked) 1f else 0f, tween(160, easing = MakaraEase), label = "anahtar")
    Spacer(
        Modifier
            .size(width = 48.dp, height = 28.dp)
            .drawBehind {
                val p = on.value
                val round = CornerRadius(size.height / 2)
                drawRoundRect(lerp(Makara.SurfaceHigh, SwitchOnTrack, p), cornerRadius = round)
                val edge = 1.dp.toPx()
                drawRoundRect(
                    ControlEdge,
                    topLeft = Offset(edge / 2, edge / 2),
                    size = Size(size.width - edge, size.height - edge),
                    cornerRadius = round,
                    alpha = 1f - p,
                    style = Stroke(edge),
                )
                val r = 10.dp.toPx()
                val x = size.height / 2 + (size.width - size.height) * p
                drawCircle(lerp(Makara.Muted, Makara.Amber, p), radius = r, center = Offset(x, size.height / 2))
            }
    )
}

/** Başka yere götüren satır: sağda ok */
@Composable
internal fun LinkRow(title: String, hint: String? = null, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            SettingTitle(title)
            if (hint != null) SettingHint(hint)
        }
        Spacer(Modifier.width(12.dp))
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = Makara.Muted, modifier = Modifier.size(24.dp))
    }
}

internal enum class PillKind { OUTLINE, AMBER, DANGER }

/** 44 dp hap düğme */
@Composable
internal fun PillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, kind: PillKind = PillKind.OUTLINE, enabled: Boolean = true) {
    val look = when (kind) {
        PillKind.OUTLINE -> Modifier.border(1.dp, ControlEdge, CircleShape)
        PillKind.AMBER -> Modifier.background(Makara.Amber)
        PillKind.DANGER -> Modifier.background(Makara.Error)
    }
    Box(
        modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .then(look)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MakaraType.Label,
            color = when {
                !enabled -> Makara.Muted
                kind == PillKind.AMBER -> Makara.OnAmber
                kind == PillKind.DANGER -> Makara.OnError
                else -> Makara.Cream
            },
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Kenara basılı tutma ayarı videonun üstünde: soldaki ya da sağdaki %25'lik bölgeye dokun, altındaki
 * seçeneklerden ne yapacağını seç. Kehribar çerçeve seçilen kenara kayar.
 */
@Composable
internal fun EdgeHoldPicker(
    cover: VideoItem?,
    left: EdgeHoldAction,
    right: EdgeHoldAction,
    rightSelected: Boolean,
    onSelectSide: (right: Boolean) -> Unit,
    onPick: (EdgeHoldAction) -> Unit,
) {
    val density = LocalDensity.current
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(MakaraShape.Tile)
            .background(Makara.SurfaceHigh)
    ) {
        val zone = maxWidth * 0.25f
        if (cover != null) {
            AsyncImage(
                model = VideoThumb(cover.uri, 720),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Text(
            str(R.string.edge_middle),
            style = MakaraType.BodySmall.copy(shadow = Shadow(Makara.Black, Offset(0f, 2f), 6f)),
            color = Makara.Cream,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.BottomCenter).width(maxWidth * 0.5f).padding(bottom = 12.dp),
        )
        val zoneStyle = fitWords(EdgeHoldAction.entries.map { it.title }, MakaraType.Label, zone - 8.dp)
        EdgeZone(left.title, zoneStyle, str(R.string.hold_left), !rightSelected, Modifier.align(Alignment.CenterStart).width(zone)) { onSelectSide(false) }
        EdgeZone(right.title, zoneStyle, str(R.string.hold_right), rightSelected, Modifier.align(Alignment.CenterEnd).width(zone)) { onSelectSide(true) }
        val frame = animateFloatAsState(if (rightSelected) 1f else 0f, tween(220, easing = MakaraEase), label = "kenar çerçevesi")
        val travel = with(density) { (maxWidth - zone).toPx() }
        Spacer(
            Modifier
                .align(Alignment.CenterStart)
                .graphicsLayer { translationX = travel * frame.value }
                .width(zone)
                .fillMaxHeight()
                .border(2.dp, Makara.Amber, MakaraShape.Tile)
        )
    }
    Spacer(Modifier.height(4.dp))
    UnderlineTabs(
        options = EdgeHoldAction.entries,
        selected = if (rightSelected) right else left,
        label = { it.title },
        onSelect = onPick,
    )
}

@Composable
private fun EdgeZone(text: String, style: TextStyle, side: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .fillMaxHeight()
            .background(Makara.Black.copy(alpha = 0.74f))
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = "$side: $text" }
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = style, color = Makara.Cream, textAlign = TextAlign.Center, modifier = Modifier.clearAndSetSemantics { })
    }
}

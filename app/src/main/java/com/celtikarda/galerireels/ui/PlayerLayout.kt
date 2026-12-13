package com.celtikarda.galerireels.ui

import com.celtikarda.galerireels.R
import com.celtikarda.galerireels.Strings
import com.celtikarda.galerireels.str

/** Oynatıcı ekran yoğunluğu: yüksekliğe göre. */
enum class PlayerDensity { REGULAR, COMPACT, TIGHT }

/** Ekran yüksekliğinden (dp) yoğunluk seçer. */
fun playerDensity(heightDp: Float): PlayerDensity = when {
    heightDp >= 560f -> PlayerDensity.REGULAR
    heightDp >= 360f -> PlayerDensity.COMPACT
    else -> PlayerDensity.TIGHT
}

/** Yoğunluğa göre oynatıcı ölçüleri (dp). */
data class PlayerMetrics(
    val density: PlayerDensity,
    val buttonDp: Int,
    val gapDp: Int,
    val topBarDp: Int,
    val bottomAreaDp: Int,
    val showLikeCount: Boolean,
    val showDetailLines: Boolean,
    val pillInInfo: Boolean
)

fun playerMetrics(density: PlayerDensity): PlayerMetrics = when (density) {
    PlayerDensity.REGULAR -> PlayerMetrics(density, 46, 10, 56, 150, true, true, false)
    PlayerDensity.COMPACT -> PlayerMetrics(density, 44, 8, 48, 64, true, true, true)
    PlayerDensity.TIGHT -> PlayerMetrics(density, 44, 8, 48, 56, false, false, true)
}

/** Sağ sütundaki düğmeler. */
enum class RailAction { DELETE, LIKE, SHARE, SPEED, LOCK }

/** Sütun sırası: silme (yalnız silme modunda), beğeni, paylaş, hız (yalnız video), kilit. */
fun railActions(isPhoto: Boolean, deleting: Boolean): List<RailAction> = buildList {
    if (deleting) add(RailAction.DELETE)
    add(RailAction.LIKE)
    add(RailAction.SHARE)
    if (!isPhoto) add(RailAction.SPEED)
    add(RailAction.LOCK)
}

data class RailFit(val shown: List<RailAction>, val overflow: List<RailAction>)

/** Sığana kadar sondan düşürür; DELETE ve LIKE asla düşmez. */
fun fitRail(actions: List<RailAction>, availableDp: Float, m: PlayerMetrics): RailFit {
    fun height(list: List<RailAction>): Float {
        val n = list.size
        if (n == 0) return 0f
        val likeCount = if (RailAction.LIKE in list && m.showLikeCount) 17 else 0
        return (n * m.buttonDp + (n - 1) * m.gapDp + likeCount).toFloat()
    }

    val shown = actions.toMutableList()
    while (height(shown) > availableDp) {
        val idx = shown.indexOfLast { it != RailAction.DELETE && it != RailAction.LIKE }
        if (idx < 0) break
        shown.removeAt(idx)
    }
    return RailFit(shown, actions.filter { it !in shown })
}

/** Sütuna ayrılabilen yükseklik (dp). */
fun railBudgetDp(heightDp: Float, topInsetDp: Float, bottomInsetDp: Float, m: PlayerMetrics): Float =
    heightDp - topInsetDp - bottomInsetDp - m.topBarDp - m.bottomAreaDp - 16f

/** Kare numarası: 4 haneye sıfır dolgulu, daha uzunsa olduğu gibi. */
fun frameNumber(n: Int): String = n.toString().padStart(4, '0')

/** İzlenme sırası: sayım yapıldıysa views zaten dahil, yapılmadıysa +1. */
fun watchOrdinal(views: Int, countedNow: Boolean): Int = if (countedNow) views else views + 1

/** İngilizce sıra sayısı: 1st, 2nd, 3rd, 4th, 11th, 12th, 13th, 21st ... */
fun englishOrdinal(n: Int): String {
    val lastTwo = n % 100
    val suffix = if (lastTwo in 11..13) "th" else when (n % 10) {
        1 -> "st"
        2 -> "nd"
        3 -> "rd"
        else -> "th"
    }
    return "$n$suffix"
}

/** Dile göre sıra metni: Türkçe düz sayı ("12" + ". kez"), İngilizce "12th". */
private fun ordinalText(n: Int): String = if (Strings.locale.language == "tr") n.toString() else englishOrdinal(n)

/** Alt bilgi satırı: "12. kez izliyorsun" / "İlk kez bakıyorsun". */
fun watchLine(isPhoto: Boolean, ordinal: Int): String = when {
    isPhoto && ordinal <= 1 -> str(R.string.view_first)
    isPhoto -> str(R.string.view_nth, ordinalText(ordinal))
    ordinal <= 1 -> str(R.string.watch_first)
    else -> str(R.string.watch_nth, ordinalText(ordinal))
}

/** Sıradaki hapının etiketi: otomatik geçişte "Otomatik", değilse "Sıradaki". */
fun nextPillLabel(auto: Boolean): String =
    if (auto) str(R.string.player_auto) else str(R.string.player_next)

/** Sıradaki hapı: sıradaki kare varsa ve silme modunda değilse görünür. */
fun pillShown(hasNext: Boolean, deleting: Boolean): Boolean = hasNext && !deleting

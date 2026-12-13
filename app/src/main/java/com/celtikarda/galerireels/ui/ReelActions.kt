package com.celtikarda.galerireels.ui

import androidx.compose.runtime.Immutable

/** Bir Reels sayfasının bağlandığı bütün eylemler; ⋮ menüsü ve hareketler aynı geri çağrıları kullanır. */
@Immutable
internal class ReelActions(
    /** Parlaklık / ses kaydırma ve iki parmakla kademeli yakınlaştırma */
    val onAdjust: (side: Int, delta: Float) -> Unit,
    val onAdjustEnd: () -> Unit,
    val onZoomBy: (delta: Float) -> Unit,
    val onZoomEnd: () -> Unit,
    val onTogglePause: () -> Unit,
    val onSpeedHold: (Boolean) -> Unit,
    val onRewindHold: (Boolean) -> Unit,
    val onClearHold: (Boolean) -> Unit,
    val onDoubleTapLike: () -> Unit,
    val onToggleLike: () -> Unit,
    val onRemoveOneLike: () -> Unit,
    val onClearLikes: () -> Unit,
    val onViewsTap: () -> Unit,
    val onShare: () -> Unit,
    /** Ekran kilidi: dokunuşlar videoya gitmez */
    val onLock: () -> Unit,
    val onToggleMute: () -> Unit,
    val onToggleBoost: () -> Unit,
    val onAddToList: () -> Unit,
    val onToggleFavorite: () -> Unit,
    val onInfo: () -> Unit,
    val onSeek: (Float) -> Unit,
    /** Tam ekranda kenarlara çift dokununca ±10 sn */
    val onSeekBy: (Long) -> Unit,
    val onStepFrame: (forward: Boolean) -> Unit,
    val onPickSpeed: (Float) -> Unit,
    val onPickSleep: (minutes: Int) -> Unit,
    val onToggleAutoNext: () -> Unit,
    val onPip: () -> Unit,
    val onAbLoop: () -> Unit,
    val onSaveFrame: () -> Unit,
    val onTrim: () -> Unit,
    /** Temizlik modunda: videoyu silinecekler listesine ekler (sola kaydırma ya da çöp kutusu) */
    val onDelete: (() -> Unit)?,
    /** ⋮ menüsünün ilk satırı: silme modunu açar (Temizlik'te ve modun içindeyken null) */
    val onDeleteMode: (() -> Unit)?,
)

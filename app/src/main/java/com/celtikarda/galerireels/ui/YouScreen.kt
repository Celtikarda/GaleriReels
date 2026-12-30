package com.celtikarda.galerireels.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.celtikarda.galerireels.GalleryViewModel
import com.celtikarda.galerireels.MediaActions
import com.celtikarda.galerireels.R
import com.celtikarda.galerireels.achievements
import com.celtikarda.galerireels.plural
import com.celtikarda.galerireels.recapYearFor
import java.time.LocalDate
import com.celtikarda.galerireels.str
import com.celtikarda.galerireels.unlockedCount

/** Sen sekmesi: bu ay (dokununca aylık özet) ve altında kutusuz Makara satırları (başarımlar, temizlik, ayarlar) */
@Composable
fun YouScreen(
    vm: GalleryViewModel,
    onOpenRecap: () -> Unit,
    onOpenYearRecap: (Int) -> Unit,
    onOpenAchievements: () -> Unit,
    onOpenSettings: () -> Unit,
    contentBottomPadding: Dp,
) {
    val recap = remember(vm.stats.historyRevision, vm.videoCount, vm.stats.mediaMode) { vm.monthlyRecap() }
    val unlocked = unlockedCount(vm.stats.unlocked)
    val freeable = remember(vm.stats.historyRevision, vm.videoCount, vm.stats.mediaMode) {
        if (MediaActions.trashSupported) vm.unwatched().sumOf { it.sizeBytes } else 0L
    }
    // 20 Aralık–15 Ocak: yıl özeti en üstte
    val recapYear = remember { recapYearFor(LocalDate.now()) }
    val yearRecap = remember(recapYear, vm.stats.historyRevision, vm.videoCount) { recapYear?.let(vm::yearRecap) }
    var cleanupOpen by rememberSaveable { mutableStateOf(false) }
    if (cleanupOpen) CleanupSheet(vm, onDismiss = { cleanupOpen = false })
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = contentBottomPadding)
    ) {
        SectionTitle(str(R.string.tab_you))
        Spacer(Modifier.height(12.dp))
        if (yearRecap != null && yearRecap.showable) {
            YearRecapTile(yearRecap, onClick = { onOpenYearRecap(yearRecap.year) })
            Spacer(Modifier.height(10.dp))
        }
        ThisMonthTile(recap, onClick = onOpenRecap, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Text(
            str(
                R.string.you_month_line,
                plural(R.plurals.n_days, recap.activeDays, formatCount(recap.activeDays)),
                plural(R.plurals.n_likes, recap.newLikes, formatCount(recap.newLikes)),
            ),
            style = MakaraType.BodySmall,
            color = Makara.Muted,
        )
        Spacer(Modifier.height(12.dp))
        YouRow(
            iconRes = R.drawable.ic_trophy,
            iconTint = Makara.Amber,
            title = str(R.string.achievements),
            detail = str(R.string.achievements_progress, formatCount(unlocked), formatCount(achievements.size)),
            trailingCounter = "${unlocked.toString().padStart(2, '0')}/${achievements.size.toString().padStart(2, '0')}",
            trailingColor = Makara.Cream,
            showDivider = true,
            onClick = onOpenAchievements,
        )
        // Silme için çöp kutusu gerekiyor (Android 11+); yoksa ana ekranda da Temizlik çıkmaz
        if (MediaActions.trashSupported) {
            YouRow(
                iconRes = R.drawable.ic_delete_sweep,
                iconTint = Makara.Amber,
                title = str(R.string.cleanup),
                detail = if (recap.cleanedBytes > 0) str(R.string.you_cleaned_month, formatSize(recap.cleanedBytes))
                else str(R.string.cleanup_hint),
                trailingCounter = if (freeable > 0) formatSize(freeable).upper() else null,
                trailingColor = Makara.Amber,
                showDivider = true,
                onClick = { cleanupOpen = true },
            )
        }
        YouRow(
            iconRes = R.drawable.ic_settings,
            iconTint = Makara.Muted,
            title = str(R.string.settings),
            detail = str(R.string.you_settings_detail),
            trailingCounter = null,
            trailingColor = Makara.Muted,
            showDivider = false,
            onClick = onOpenSettings,
        )
    }
}

/** Karanlık Oda editoryal satırı: kutusuz, zemin üstünde ince ayırıcı ve sağda büyük sayaç veya ok */
@Composable
private fun YouRow(
    iconRes: Int,
    iconTint: Color,
    title: String,
    detail: String,
    trailingCounter: String?,
    trailingColor: Color,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .clickable(onClick = onClick)
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(
                painterResource(iconRes),
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(title, style = MakaraType.Title, color = Makara.Cream)
                Spacer(Modifier.height(2.dp))
                Text(detail, style = MakaraType.BodySmall, color = Makara.Muted)
            }
            if (trailingCounter != null) {
                Text(trailingCounter, style = MakaraType.Counter, color = trailingColor)
            } else {
                Icon(
                    painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = Makara.Muted,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        if (showDivider) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(Makara.Outline))
        }
    }
}

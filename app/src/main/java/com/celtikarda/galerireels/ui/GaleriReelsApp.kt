package com.celtikarda.galerireels.ui

import androidx.compose.foundation.layout.asPaddingValues

import androidx.compose.foundation.layout.navigationBars

import androidx.compose.foundation.layout.WindowInsets

import androidx.compose.foundation.layout.navigationBarsPadding

import com.celtikarda.galerireels.Album

import com.celtikarda.galerireels.R
import com.celtikarda.galerireels.str
import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.celtikarda.galerireels.AppUpdate
import com.celtikarda.galerireels.DataFolder
import com.celtikarda.galerireels.GalleryViewModel
import com.celtikarda.galerireels.MediaAccess
import com.celtikarda.galerireels.MediaActions
import com.celtikarda.galerireels.MediaMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun GaleriReelsApp(
    openVideoId: Long? = null,
    openCleanupIds: List<Long>? = null,
    /** "Şununla aç" ile gelen video ve türü */
    openExternal: Pair<Uri, String?>? = null,
    /** Anı ya da makara bildirimine dokunuldu: bugünün makarası açılır */
    openMemories: Boolean = false,
    /** "Özetin hazır" bildirimine dokunuldu: o yılın özeti açılır */
    openYearRecap: Int? = null,
    vm: GalleryViewModel = viewModel(),
) {
    val context = LocalContext.current
    var access by rememberSaveable { mutableStateOf(MediaAccess.current(context)) }
    var askedOnce by rememberSaveable { mutableStateOf(false) }
    // İzin penceresinden her dönüşte artar; "daha fazla seç" sonrası yeniden yüklemeyi tetikler
    var reloadKey by rememberSaveable { mutableIntStateOf(0) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        askedOnce = true
        access = MediaAccess.current(context)
        reloadKey++
    }
    val requestAccess = { launcher.launch(MediaAccess.permissions) }

    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showAchievements by rememberSaveable { mutableStateOf(false) }
    var showRecap by rememberSaveable { mutableStateOf(false) }
    var yearRecapYear by rememberSaveable { mutableStateOf<Int?>(null) }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(HomeTab.REEL) }
    val scope = rememberCoroutineScope()
    // Android'in klasör seçme penceresi; seçilen klasöre beğeni ve izlenmeler yazılır
    val folderPicker = rememberLauncherForActivityResult(OpenDocumentTreeShowStorage()) { tree ->
        if (tree == null) return@rememberLauncherForActivityResult
        scope.launch {
            vm.useFolder(tree)
                .onSuccess { restored ->
                    val text = if (restored > 0) str(R.string.data_restored, restored) else str(R.string.data_saving_here)
                    Toast.makeText(context, text, Toast.LENGTH_LONG).show()
                }
                .onFailure { Toast.makeText(context, str(R.string.folder_unusable), Toast.LENGTH_LONG).show() }
        }
    }
    val launchFolderPicker: () -> Unit = {
        scope.launch {
            val start = withContext(Dispatchers.IO) { DataFolder.prepareSuggested(context) }
            folderPicker.launch(start)
        }
    }
    // Android 8-9: klasörü önceden açmak için yazma izni gerekir. Okuma izni zaten verildiyse
    // aynı gruptan olduğu için Android pencere göstermeden verir; reddedilse de seçici açılır.
    val writePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        launchFolderPicker()
    }
    val pickFolder: () -> Unit = {
        if (Build.VERSION.SDK_INT < 29 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            writePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            launchFolderPicker()
        }
    }

    // Kullanıcı ayarlardan izni değiştirip dönmüş olabilir
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        access = MediaAccess.current(context)
        // Favoriler galeri uygulamasından değişmiş olabilir; gün de değişmiş olabilir
        vm.refreshFavorites()
        vm.refreshGallery()
        vm.refreshDaily()
        if (vm.stats.loaded) {
            vm.stats.markActiveToday()
            vm.checkAchievements()
        }
    }
    // Uygulama arka plana geçerken bekleyen beğeni / izlenme kaydını hemen yaz
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        vm.stats.flush()
    }

    LaunchedEffect(access, reloadKey) {
        if (access != MediaAccess.NONE) vm.load(access to reloadKey)
    }

    LaunchedEffect(openCleanupIds, vm.loaded) {
        if (openCleanupIds != null && vm.loaded) vm.openCleanup(firstIds = openCleanupIds)
    }

    LaunchedEffect(openVideoId) {
        if (openVideoId != null) vm.openVideo(openVideoId)
    }

    LaunchedEffect(vm.loaded) {
        if (!vm.loaded) return@LaunchedEffect
        if (openYearRecap != null) yearRecapYear = openYearRecap
        else if (openMemories) vm.todayReel().firstOrNull()?.let(vm::openToday)
    }

    LaunchedEffect(openExternal) {
        openExternal?.let { (uri, type) -> vm.openExternal(uri, type) }
    }

    // Yeni sürüm var mı; açılışı yavaşlatmasın diye videolar yüklendikten sonra
    LaunchedEffect(vm.loaded) {
        if (vm.loaded) vm.updates.check()
    }

    // Uygulama arka plana gidince gizlenen klasörler tekrar kilitlenir
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.hiddenLock.lock() }

    val openAlbum = vm.openAlbum
    val motion = remember { HomeMotion() }
    // Video açılınca alttaki sayfa bellekten çıkar; yazılan arama, seçilen ay, kaydırma yeri burada bekler
    val saved = rememberSaveableStateHolder()
    // Sayfa geri tuşuyla kapatılınca unutulur, bir dahaki sefere baştan açılır
    val closePage: (Page) -> Unit = { page ->
        when (page) {
            Page.SEARCH -> showSearch = false
            Page.YEAR_RECAP -> yearRecapYear = null
            Page.RECAP -> showRecap = false
            Page.ACHIEVEMENTS -> showAchievements = false
            Page.SETTINGS -> showSettings = false
        }
        saved.removeState(page)
    }
    // "Şununla aç" ile gelindiyse oynatıcıdan çıkınca gelinen uygulamaya dönülür
    val closePlayer: () -> Unit = {
        val fromOutside = vm.openedFromOutside
        if (!fromOutside) motion.closing()
        vm.close()
        if (fromOutside) (context as? Activity)?.finish()
    }
    BackHandler(enabled = openAlbum != null) { closePlayer() }
    BackHandler(enabled = openAlbum == null && showSettings) { closePage(Page.SETTINGS) }
    BackHandler(enabled = openAlbum == null && showAchievements) { closePage(Page.ACHIEVEMENTS) }
    BackHandler(enabled = openAlbum == null && showRecap) { closePage(Page.RECAP) }
    BackHandler(enabled = openAlbum == null && yearRecapYear != null) { closePage(Page.YEAR_RECAP) }
    BackHandler(enabled = openAlbum == null && showSearch) { closePage(Page.SEARCH) }
    // Sekmelerin üstünde açılan bir sayfa (ayarlar, özetler, başarımlar, arama) yok
    val noPage = !showSettings && !showAchievements && !showRecap && yearRecapYear == null && !showSearch
    // Sevdiklerim / Sen sekmesindeyken geri tuşu önce Makara'ya döner
    BackHandler(enabled = openAlbum == null && noPage && tab != HomeTab.REEL) {
        tab = HomeTab.REEL
    }

    // Tek koyu tema: durum ve gezinme çubuğu simgeleri her zaman açık renk
    val view = LocalView.current
    SideEffect {
        val activity = view.context as? Activity ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(activity.window, view)
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
    }

    val bottomSpace = BottomBarSpace + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    MakaraTheme {
        CompositionLocalProvider(LocalAppColors provides MakaraAppColors, LocalHomeMotion provides motion) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(if (openAlbum != null) Color.Black else MakaraAppColors.background),
            ) {
                // İzin yokken ya da galeri okunurken oynatıcı açılmaz
                val playing = openAlbum.takeIf { access != MediaAccess.NONE && vm.loaded && vm.totalVideoCount > 0 }
                // Klasör sorusu videonun önüne geçmez, kapanınca çıkar
                val askFolder = playing == null && vm.askFolder
                if (playing != null) {
                    key(playing.id) { ReelsScreen(vm = vm, album = playing, onBack = closePlayer) }
                }
                // Video karesinden büyürken ana ekran bir an daha oynatıcının üstünde durur
                val homeInFront = playing == null || motion.holdsHome
                // Sonra da kapanışa hazır bekler; az bellekli telefonda bellekten çıkar, kapanınca yeniden kurulur
                val homeWaits = motion.homeBuilt && noPage && tab == HomeTab.REEL && !isLowRam(context)
                if (homeInFront || homeWaits) when {
                    access == MediaAccess.NONE -> PermissionScreen(
                        deniedBefore = askedOnce,
                        onRequest = requestAccess,
                        onOpenSettings = {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                            )
                        },
                    )
                    !vm.loaded -> LoadingScreen()
                    askFolder -> FolderSetupScreen(
                        onPick = pickFolder,
                        onLater = vm::dismissFolderPrompt,
                    )
                    vm.totalVideoCount == 0 -> {
                        val mode = vm.stats.mediaMode
                        val hasOther = vm.totalAnyMediaCount > 0
                        MessageScreen(
                            title = str(when (mode) { MediaMode.VIDEOS -> R.string.no_videos_found; MediaMode.PHOTOS -> R.string.no_photos_found; MediaMode.ALL -> R.string.no_media_found }),
                            body = when {
                                access == MediaAccess.PARTIAL -> str(R.string.only_selected)
                                hasOther -> str(if (mode == MediaMode.PHOTOS) R.string.no_photos_other_mode else R.string.no_videos_other_mode)
                                else -> str(R.string.gallery_empty)
                            },
                            buttonText = when {
                                access == MediaAccess.PARTIAL -> str(R.string.select_media)
                                hasOther -> str(R.string.show_all_media)
                                else -> null
                            },
                            onButton = {
                                if (access == MediaAccess.PARTIAL) requestAccess()
                                else vm.setMediaMode(MediaMode.ALL)
                            },
                        )
                    }
                    showSearch -> saved.SaveableStateProvider(Page.SEARCH) {
                        SearchScreen(vm = vm, onBack = { closePage(Page.SEARCH) })
                    }
                    yearRecapYear != null -> saved.SaveableStateProvider(Page.YEAR_RECAP) {
                        yearRecapYear?.let { YearRecapScreen(vm = vm, year = it, onBack = { closePage(Page.YEAR_RECAP) }) }
                    }
                    showRecap -> saved.SaveableStateProvider(Page.RECAP) {
                        RecapScreen(vm = vm, onBack = { closePage(Page.RECAP) })
                    }
                    showAchievements -> saved.SaveableStateProvider(Page.ACHIEVEMENTS) {
                        AchievementsScreen(vm = vm, onBack = { closePage(Page.ACHIEVEMENTS) })
                    }
                    showSettings -> saved.SaveableStateProvider(Page.SETTINGS) {
                        SettingsScreen(
                            vm = vm,
                            onPickFolder = pickFolder,
                            onBack = { closePage(Page.SETTINGS) },
                        )
                    }
                    tab == HomeTab.LISTS -> saved.SaveableStateProvider(HomeTab.LISTS) {
                        ListsScreen(vm = vm, contentBottomPadding = bottomSpace)
                    }
                    tab == HomeTab.YOU -> saved.SaveableStateProvider(HomeTab.YOU) {
                        YouScreen(
                            vm = vm,
                            onOpenRecap = { showRecap = true },
                            onOpenYearRecap = { yearRecapYear = it },
                            onOpenAchievements = { showAchievements = true },
                            onOpenSettings = { showSettings = true },
                            contentBottomPadding = bottomSpace,
                        )
                    }
                    // Videodan ya da başka sekmeden dönünce ana ekran kaldığı yerden devam eder
                    else -> saved.SaveableStateProvider(HomeTab.REEL) {
                        DisposableEffect(motion) {
                            motion.homeBuilt = true
                            onDispose { motion.homeBuilt = false }
                        }
                        Backstage(hidden = !homeInFront) {
                            AlbumsScreen(
                                vm = vm,
                                hidden = !homeInFront,
                                partialAccess = access == MediaAccess.PARTIAL,
                                onSelectMore = requestAccess,
                                onOpenSettings = { showSettings = true },
                                onOpenRecap = { showRecap = true },
                                onOpenYearRecap = { yearRecapYear = it },
                                onOpenSearch = { showSearch = true },
                                contentBottomPadding = bottomSpace,
                            )
                        }
                    }
                }
                // Ana ekrandan videoya geçerken taneler hızla söner
                val flew = remember(openAlbum == null) { motion.flight != null }
                if (openAlbum != null && !flew) SnowLeave()
                // Video izlerken ve klasör sorulurken araya girmesin; ana ekrana gelince gösterilir
                val update = vm.updates.available
                val onHome = vm.loaded && openAlbum == null && !askFolder
                if (update != null && vm.updates.showPrompt && onHome) {
                    UpdateDialog(update = update, onDismiss = vm.updates::dismissPrompt)
                }
                // Kaydırılan sayfalarda (ana ekran, ayarlar, başarımlar, özet) durum çubuğunun arkası
                if (vm.loaded && openAlbum == null) StatusBarScrim(Modifier.align(Alignment.TopCenter))

                // Yüzen alt menü yalnızca ana ekran sekmelerinde; oynatıcı, ayarlar, özet ve başarımlarda gizli
                val onTabs = onHome && access != MediaAccess.NONE && vm.totalVideoCount > 0 && noPage
                if (onTabs) {
                    FloatingBottomBar(
                        current = tab,
                        onSelect = { picked ->
                            if (picked.opensPlayer()) {
                                vm.albumTiles().firstOrNull { it.id == Album.ALL }?.let(vm::open)
                            } else {
                                tab = picked
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 16.dp),
                    )
                }

                FlightOverlay(motion)

                // Yeni başarım açılınca üstte birkaç saniye kutlama
                val unlocked = vm.newlyUnlocked
                var shownUnlocked by remember { mutableStateOf(unlocked) }
                if (unlocked.isNotEmpty()) shownUnlocked = unlocked
                LaunchedEffect(unlocked) {
                    if (unlocked.isNotEmpty()) {
                        delay(4000)
                        vm.consumeUnlocked()
                    }
                }
                AnimatedVisibility(
                    visible = unlocked.isNotEmpty(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 8.dp),
                    enter = fadeIn() + slideInVertically(),
                    exit = fadeOut(),
                ) {
                    AchievementBanner(
                        unlocked = shownUnlocked,
                        onClick = {
                            vm.consumeUnlocked()
                            vm.close()
                            showSettings = false
                            showRecap = false
                            yearRecapYear = null
                            showAchievements = true
                        },
                    )
                }
            }
        }
    }
}

/** Sekmelerin üstünde açılan sayfalar; adları saklanan ekran durumunun anahtarı */
private enum class Page { SEARCH, YEAR_RECAP, RECAP, ACHIEVEMENTS, SETTINGS }

/** Sayfa sonunda bırakılan boşluk: menü (16 + 64 dp) + nefes payı, üstüne gezinme çubuğu */
private val BottomBarSpace = 110.dp

/** Videolar galeriden okunurken (çok videoda bir iki saniye sürebiliyor) */
@Composable
private fun LoadingScreen() {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppLogo(size = 96.dp)
        Spacer(Modifier.height(18.dp))
        Text("Galeri Reels", color = appColors.textPrimary, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(str(R.string.preparing), color = appColors.textSecondary, fontSize = 15.sp)
        Spacer(Modifier.height(24.dp))
        CircularProgressIndicator(color = appColors.textSecondary, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun PermissionScreen(deniedBefore: Boolean, onRequest: () -> Unit, onOpenSettings: () -> Unit) {
    MessageScreen(
        title = str(R.string.onboarding_title),
        body = if (deniedBefore) {
            str(R.string.perm_denied)
        } else {
            str(R.string.perm_explain)
        },
        buttonText = str(R.string.allow_gallery),
        onButton = onRequest,
        secondaryText = if (deniedBefore) str(R.string.open_settings) else null,
        onSecondary = onOpenSettings,
    )
}

/** Beğeni ve izlenmelerin uygulama silinse de kalması için bir kez klasör seçtirir ([GalleryViewModel.askFolder]) */
@Composable
private fun FolderSetupScreen(onPick: () -> Unit, onLater: () -> Unit) {
    MessageScreen(
        title = str(R.string.protect_data_title),
        body = str(R.string.protect_data_body),
        buttonText = str(R.string.choose_folder),
        onButton = onPick,
        secondaryText = str(R.string.not_now),
        onSecondary = onLater,
    )
}

@Composable
private fun MessageScreen(
    title: String,
    body: String,
    buttonText: String?,
    onButton: () -> Unit,
    secondaryText: String? = null,
    onSecondary: () -> Unit = {},
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppLogo(size = 72.dp)
        Spacer(Modifier.height(20.dp))
        Text(title, color = appColors.textPrimary, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Text(body, color = appColors.textSecondary, fontSize = 16.sp, textAlign = TextAlign.Center)
        if (buttonText != null) {
            Spacer(Modifier.height(28.dp))
            Button(onClick = onButton) { Text(buttonText) }
        }
        if (secondaryText != null) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onSecondary) { Text(secondaryText) }
        }
    }
}

/**
 * GitHub'da yeni sürüm çıkınca bir kez gösterilir; "Şimdilik geç" denirse Ayarlar › Uygulama'da durur.
 * Makara alttan gelen kart (Varyasyon 1): kehribar vX.Y rozeti + 01/02/03 editoryal liste + tam genişlik İndir.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateDialog(update: AppUpdate, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val items = remember(update.notes) { parseUpdateItems(update.notes) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Makara.Surface,
        contentColor = Makara.Cream,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
        ) {
            // Üst rozet + sürüm başlığı
            Row(
                Modifier.fillMaxWidth().padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier
                        .clip(MakaraShape.Default)
                        .background(Makara.Amber)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("v${update.version}".upper(), style = MakaraType.Display, color = Makara.OnAmber)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        update.title.ifBlank { str(R.string.new_version, update.version) },
                        style = MakaraType.Title,
                        color = Makara.Cream,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(str(R.string.opens_github), style = MakaraType.BodySmall, color = Makara.Muted)
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Makara.Outline))

            // 01 / 02 / 03 numaralı editoryal değişiklik listesi
            if (items.isNotEmpty()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    items.forEachIndexed { index, text ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                (index + 1).toString().padStart(2, '0'),
                                style = MakaraType.Counter,
                                color = if (index < 2) Makara.Amber else Makara.Muted,
                            )
                            Text(
                                text,
                                style = MakaraType.Body,
                                color = Makara.CreamSoft,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (index < items.lastIndex) {
                            Box(Modifier.fillMaxWidth().height(1.dp).background(Makara.Outline))
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(str(R.string.update_install_hint), style = MakaraType.BodySmall, color = Makara.Muted)
            Spacer(Modifier.height(16.dp))

            // Tam genişlik kehribar İndir + altta sakin "Şimdilik geç"
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(CircleShape)
                    .background(Makara.Amber)
                    .clickable(role = Role.Button) {
                        onDismiss()
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.downloadUrl)))
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(str(R.string.update_download_cta), style = MakaraType.Label, color = Makara.OnAmber)
            }
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Text(str(R.string.update_skip), style = MakaraType.Label, color = Makara.Muted)
            }
        }
    }
}

/** GitHub sürüm notlarını temiz madde listesine çevirir (başlıklar, boş satırlar ve Markdown işaretleri sadeleşir) */
internal fun parseUpdateItems(markdown: String): List<String> = markdown
    .lines()
    .map { it.trim() }
    .filter { it.isNotBlank() && !it.startsWith("#") && !it.startsWith("---") }
    .map { line ->
        line.removePrefix("- ")
            .removePrefix("* ")
            .removePrefix("• ")
            .replace("**", "")
            .replace("`", "")
            .trim()
    }
    .filter { it.isNotBlank() }

/**
 * Klasör seçici; Android 8-9'da dahili depolama varsayılan olarak gizli olduğu için
 * (seçici boş "Son" ekranıyla açılıyor) onu açık göstermesini ister.
 */
private class OpenDocumentTreeShowStorage : ActivityResultContracts.OpenDocumentTree() {
    override fun createIntent(context: Context, input: Uri?): Intent =
        super.createIntent(context, input).putExtra("android.content.extra.SHOW_ADVANCED", true)
}

package com.celtikarda.galerireels.ui
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row

import com.celtikarda.galerireels.plural
import com.celtikarda.galerireels.str
import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.graphics.drawable.Icon as SystemIcon
import android.media.AudioManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.view.KeyEvent
import com.celtikarda.galerireels.MainActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.celtikarda.galerireels.Album
import com.celtikarda.galerireels.BackgroundPlayService
import com.celtikarda.galerireels.EdgeHoldAction
import com.celtikarda.galerireels.GalleryViewModel
import com.celtikarda.galerireels.MediaActions
import com.celtikarda.galerireels.PlayerHint
import com.celtikarda.galerireels.R
import com.celtikarda.galerireels.ReelsPlayback
import com.celtikarda.galerireels.VideoItem
import com.celtikarda.galerireels.nextHint
import com.celtikarda.galerireels.saveFrameAsPhoto
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.pow
import kotlin.math.roundToInt

@Composable
fun ReelsScreen(vm: GalleryViewModel, album: Album, onBack: () -> Unit) {
    val items = vm.items
    val pagerState = rememberPagerState { vm.items.size }
    // Video bitince sıradaki, kaydırma bitmesini beklemeden hemen oynamaya başlar
    var advancingTo by remember { mutableStateOf<Int?>(null) }
    /** Otomatik geçişin kendi getirdiği (ya da hapından başlatılan) öğe, bkz. [movesOnByItself] */
    var flowId by remember { mutableStateOf<Long?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val activity = context as? Activity
    var fullscreen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(fullscreen) {
        val act = activity ?: return@LaunchedEffect
        act.requestedOrientation = if (fullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        val window = act.window ?: return@LaunchedEffect
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        if (fullscreen) {
            insetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            insetsController.show(WindowInsetsCompat.Type.systemBars())
            resetBrightness(act)
        }
    }

    var userPaused by remember { mutableStateOf(false) }
    var muted by rememberSaveable { mutableStateOf(false) }
    /** Ses yükseltme: 0 = normal (%100), 1 = %200; menüden aç/kapa ya da sağ kenardan kademeli */
    var boost by rememberSaveable { mutableFloatStateOf(0f) }
    /** %100 durağında biriken kaydırma (yükseltmeye geçmek için biraz daha itmek gerekir) */
    var boostDetent by remember { mutableFloatStateOf(0f) }
    val screenHaptic = LocalHapticFeedback.current
    val teaching = remember { !vm.stats.tutorialSeen }
    /** Menüden seçilen oynatma hızı (uzun basılı tutunca geçici olarak 2x) */
    var speed by rememberSaveable { mutableFloatStateOf(1f) }
    var fastForward by remember { mutableStateOf(false) }
    var rewind by remember { mutableStateOf(false) }
    var clearView by remember { mutableStateOf(false) }
    // Sade tam ekran: yatay tam ekranda bütün düğmeler / yazılar gizli, sadece video
    var hideUi by rememberSaveable { mutableStateOf(false) }
    /** Ekran kilidi (dikeyde de, yatay tam ekranda da): dokunuşlar videoya gitmez (yatarken / cepteyken izlemek için) */
    var locked by remember { mutableStateOf(false) }
    // Üst çubuktaki ⋮ menüsü: hangi öğe için açıldı, içinde hangi alt liste açık
    var menuOpen by remember { mutableStateOf(false) }
    var menuItem by remember { mutableStateOf<VideoItem?>(null) }
    var menuPage by remember { mutableStateOf<MenuPage?>(null) }
    var lockHintTick by remember { mutableIntStateOf(0) }
    /** Tam ekranda iki parmakla yakınlaştırma: 0 videonun tamamı, 1 ekranı doldurur (kenarları kırpılır) */
    var videoZoom by rememberSaveable { mutableFloatStateOf(0f) }
    /** Ekrandaki fotoğrafın yakınlaştırması; sayfa değişince sıfırlanır */
    val photoZoom = remember { PhotoZoomState() }
    var lastZoomEnd by rememberSaveable { mutableFloatStateOf(0f) }
    /** Uyku zamanlayıcısının dolacağı an (SystemClock.elapsedRealtime); kapalıysa 0 */
    var sleepAt by rememberSaveable { mutableLongStateOf(0L) }
    var sleepMinutes by rememberSaveable { mutableIntStateOf(0) }
    /** Küçük pencerede (resim içinde resim) oynuyor */
    var inPip by remember { mutableStateOf(false) }
    /** Küçük pencereye geçildi, uygulama henüz tekrar açılmadı: pencere kapanınca video durur */
    var pipEntered by remember { mutableStateOf(false) }
    // Tam ekranda sol kenarda yukarı/aşağı kaydırma: parlaklık, sağ kenarda: ses
    var adjustKind by remember { mutableIntStateOf(0) } // -1 parlaklık, 1 ses, 0 gösterge kapalı
    var adjustLevel by remember { mutableFloatStateOf(0f) }
    var adjusting by remember { mutableStateOf(false) }
    var volumeLevel by remember { mutableFloatStateOf(-1f) }
    var brightLevel by remember { mutableFloatStateOf(-1f) }
    val audioManager = remember { context.getSystemService(AudioManager::class.java) }
    LaunchedEffect(fullscreen) {
        if (!fullscreen) {
            locked = false
            hideUi = false
        }
    }

    // "Karışık sıra" / "Yeniden eskiye" bilgi baloncuğu
    var chipText by remember { mutableStateOf("") }
    var chipTick by remember { mutableIntStateOf(0) }
    var chipVisible by remember { mutableStateOf(false) }
    var inBackground by remember { mutableStateOf(false) }

    /** Otomatik geçiş: sıradaki sayfaya kayar; sıradaki yoksa false */
    fun advanceToNext(): Boolean {
        val nextIndex = pagerState.settledPage + 1
        if (nextIndex >= vm.items.size) return false
        advancingTo = nextIndex
        flowId = vm.items[nextIndex].id
        scope.launch {
            try {
                // Arka planda kare çizilmediği için kaydırma animasyonu ilerlemez
                if (inBackground) {
                    pagerState.scrollToPage(nextIndex)
                } else {
                    pagerState.animateScrollToPage(nextIndex, animationSpec = tween(AUTO_ADVANCE_SLIDE_MS))
                }
            } finally {
                // Kullanıcı kaydırmayı keserse oturduğu sayfa geçerli olur
                advancingTo = null
            }
        }
        return true
    }

    var viewCountedId by remember { mutableStateOf<Long?>(null) }
    val playback = remember {
        ReelsPlayback(
            context,
            scope,
            onViewed = {
                vm.addView(it)
                viewCountedId = it.id
            },
            onResumed = { _, ms ->
                chipText = str(R.string.resumed_from, formatDuration(ms))
                chipTick++
            },
            onTooHeavy = {
                chipText = str(R.string.video_too_heavy)
                chipTick++
            },
            onEnded = { advanceToNext() },
        )
    }
    DisposableEffect(playback) {
        onDispose {
            activity?.let { act ->
                resetBrightness(act)
                if (Build.VERSION.SDK_INT >= 31) {
                    runCatching { act.setPictureInPictureParams(PictureInPictureParams.Builder().setAutoEnterEnabled(false).build()) }
                }
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                act.window?.let { win ->
                    WindowCompat.getInsetsController(win, win.decorView)
                        .show(WindowInsetsCompat.Type.systemBars())
                }
            }
            BackgroundPlayService.stop(context)
            playback.release()
        }
    }

    // Favori isteği: Android önce kullanıcıya sorar ("Medya yönetimi" izni verildiyse sormaz)
    var pendingFavorite by remember { mutableStateOf<Pair<VideoItem, Boolean>?>(null) }
    val favoriteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val (item, favorite) = pendingFavorite ?: return@rememberLauncherForActivityResult
        pendingFavorite = null
        if (result.resultCode == Activity.RESULT_OK) {
            vm.setFavorite(item, favorite)
            chipText = str(if (favorite) R.string.fav_added else R.string.fav_removed)
            chipTick++
        }
    }
    var infoItem by remember { mutableStateOf<VideoItem?>(null) }
    // Kırp / sıkıştır ekranı açık olan video
    var trimTarget by remember { mutableStateOf<VideoItem?>(null) }
    // Tüm beğenileri kaldırmadan önce onay
    var pendingClearLikes by remember { mutableStateOf<VideoItem?>(null) }
    // ⋮ › Listeye ekle penceresi açık olan video
    var addToListItem by remember { mutableStateOf<VideoItem?>(null) }

    // Temizlik: işaretlenenler tek onayla Android'in çöp kutusuna taşınır
    val cleanup = album.id == Album.CLEANUP
    // Silme modu: normal klasörde ⋮ menüsünden açılır, Temizlik'teki gibi işaretleyip siler
    val deleteMode = vm.deleteMode
    val deleting = cleanup || deleteMode
    var pendingTrash by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var leaveAfterTrash by remember { mutableStateOf(false) }
    var exitModeAfterTrash by remember { mutableStateOf(false) }
    var askBeforeLeaving by remember { mutableStateOf(false) }
    /** Beğenilen / favori video silme modunda işaretlenmek üzere: önce sorulur */
    var pendingProtected by remember { mutableStateOf<VideoItem?>(null) }
    fun exitDeleteMode() {
        val index = vm.exitDeleteMode(vm.items.getOrNull(pagerState.settledPage)?.id)
        scope.launch {
            // Kaydırıcı yeni listeyi bir kare sonra ölçüyor; ölçtükten sonra ekrandaki videoya git
            withFrameNanos { }
            if (pagerState.currentPage != index) pagerState.scrollToPage(index)
        }
    }
    val trashLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val videos = pendingTrash
        pendingTrash = emptyList()
        if (result.resultCode == Activity.RESULT_OK && videos.isNotEmpty()) {
            vm.onTrashed(videos)
            chipText = str(R.string.size_cleaned, formatSize(videos.sumOf { it.sizeBytes }))
            chipTick++
            if (leaveAfterTrash) onBack()
            if (exitModeAfterTrash) exitDeleteMode()
        }
    }
    fun trashMarked(thenLeave: Boolean, thenExitMode: Boolean = false) {
        val videos = vm.cleanupMarked
        val request = MediaActions.trashRequest(context, videos.map { it.uri }, trash = true) ?: return
        pendingTrash = videos
        leaveAfterTrash = thenLeave
        exitModeAfterTrash = thenExitMode
        trashLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
    }
    /** Silme modundan çıkış: işaretli video varsa önce "Silinsin mi?" */
    fun requestExitDeleteMode() {
        if (vm.cleanupMarked.isNotEmpty()) askBeforeLeaving = true else exitDeleteMode()
    }
    fun markItem(item: VideoItem) {
        vm.markForCleanup(item)
        chipText = str(R.string.marked_delete)
        chipTick++
    }
    // Tam ekrandayken geri tuşu önce dikey görünüme döndürür; işaretli video varken çıkmadan önce sorar
    val leave = {
        when {
            locked -> lockHintTick += 1
            hideUi -> hideUi = false
            fullscreen -> fullscreen = false
            deleteMode -> requestExitDeleteMode()
            cleanup && vm.cleanupMarked.isNotEmpty() -> askBeforeLeaving = true
            else -> onBack()
        }
    }
    BackHandler(enabled = cleanup && vm.cleanupMarked.isNotEmpty()) { askBeforeLeaving = true }
    // Silme modunda geri tuşu klasörden değil, önce moddan çıkarır
    BackHandler(enabled = deleteMode) { requestExitDeleteMode() }
    BackHandler(enabled = fullscreen) { fullscreen = false }
    // Sade tam ekranda geri tuşu önce düğmeleri geri getirir
    BackHandler(enabled = hideUi && !locked) { hideUi = false }
    // Büyütülmüş fotoğrafta geri tuşu önce fotoğrafı tam boyuna döndürür
    BackHandler(enabled = photoZoom.zoomed && !locked) { photoZoom.animateReset(scope) }
    // Kilitliyken geri tuşu da çalışmaz; kilit simgesi gösterilir
    BackHandler(enabled = locked) { lockHintTick++ }
    LaunchedEffect(cleanup) {
        if (cleanup) {
            chipText = str(R.string.swipe_left_to_delete)
            chipTick++
        }
    }

    val page = advancingTo ?: pagerState.settledPage
    val current = items.getOrNull(page)
    // Kapanınca video kendi karesine döner: ana ekran geçişi ekrandakini buradan bilir
    val homeMotion = LocalHomeMotion.current
    SideEffect { homeMotion?.onScreen = current }
    val previous = items.getOrNull(page - 1)
    val next = items.getOrNull(page + 1)

    // Gizli klasördeyken son uygulamalar ekranındaki önizleme boş kalır (gizli video orada
    // görünüyordu). Ekran görüntüsü engellenmez; Android 13 öncesinde bu ayar yok.
    val showingHidden = album.id in vm.stats.hiddenAlbums ||
        (current != null && current.albumId in vm.stats.hiddenAlbums)
    DisposableEffect(showingHidden) {
        val act = activity
        if (Build.VERSION.SDK_INT >= 33 && act != null) act.setRecentsScreenshotEnabled(!showingHidden)
        onDispose {
            if (Build.VERSION.SDK_INT >= 33 && act != null) act.setRecentsScreenshotEnabled(true)
        }
    }

    // Kaydırma bitip sayfa oturunca o video oynar; komşuları (önce sıradaki) arkada hazırlanır
    LaunchedEffect(current?.id, previous?.id, next?.id) {
        playback.show(current, listOfNotNull(next, previous))
    }
    LaunchedEffect(current?.id) { viewCountedId = null }
    // Elle başka öğeye geçilince akış biter; o fotoğrafa geri dönülünce de kendi geçmez
    LaunchedEffect(current?.id) { if (current?.id != flowId) flowId = null }
    LaunchedEffect(current?.id) {
        userPaused = false
        fastForward = false
        rewind = false
        clearView = false
        photoZoom.reset()
    }
    /** ⋮ menüsü veya video pencereleri açıkken otomatik geçiş durur: arkada başka videoya kaymasın */
    val overlayOpen = menuOpen || infoItem != null || addToListItem != null ||
        trimTarget != null || pendingClearLikes != null || pendingProtected != null || askBeforeLeaving

    // Otomatik geçişte fotoğrafın bir sonu yok, akış ilk fotoğrafta kalıyordu: akışın getirdiği fotoğraf bir
    // süre gösterilip sıradakine geçilir. Ortaya basılı tutup bakarken (net görünüm), büyütünce ya da menü açıkken beklenir.
    LaunchedEffect(current?.id, flowId, vm.stats.autoAdvance, inBackground, clearView, photoZoom.zoomed, overlayOpen) {
        val item = current ?: return@LaunchedEffect
        if (!item.isPhoto || !movesOnByItself(true, vm.stats.autoAdvance, item.id == flowId)) return@LaunchedEffect
        if (inBackground || clearView || photoZoom.zoomed || overlayOpen) return@LaunchedEffect
        delay(PHOTO_DWELL_MS)
        if (advancingTo == null && pagerState.settledPage == page && !overlayOpen) advanceToNext()
    }
    LaunchedEffect(muted) { playback.setMuted(muted) }
    LaunchedEffect(boost) { playback.setBoost(boost) }
    LaunchedEffect(vm.stats.normalizeAudio) { playback.setNormalize(vm.stats.normalizeAudio) }
    LaunchedEffect(fastForward, speed) { playback.setSpeed(if (fastForward) 2f else speed) }
    LaunchedEffect(vm.stats.autoAdvance, overlayOpen) { playback.setAutoAdvance(vm.stats.autoAdvance && !overlayOpen) }
    LaunchedEffect(rewind) { playback.setRewinding(rewind) }

    LaunchedEffect(chipTick) {
        if (chipTick == 0) return@LaunchedEffect
        chipVisible = true
        // Uzun yazı (ör. ağır video uyarısı) okunabilsin diye daha uzun kalır
        delay(if (chipText.length > 30) 2800 else 1400)
        chipVisible = false
    }

    fun updateBackgroundNotification() {
        val item = items.getOrNull(pagerState.settledPage) ?: return
        // Bildirim kilit ekranında da görünür: gizli klasördeki videonun adı ve klasörü yazılmaz
        val hidden = item.albumId in vm.stats.hiddenAlbums
        BackgroundPlayService.startOrUpdate(
            context = context,
            title = if (hidden) str(R.string.app_name) else item.name.substringBeforeLast('.'),
            subtitle = if (hidden) str(R.string.hidden_playing) else vm.albumNameOf(item),
            paused = userPaused,
            onTogglePause = {
                userPaused = !userPaused
                playback.setPaused(userPaused)
                updateBackgroundNotification()
            },
            onNext = {
                if (items.size > 1) {
                    scope.launch {
                        val nextIndex = (pagerState.settledPage + 1) % items.size
                        pagerState.scrollToPage(nextIndex)
                        userPaused = false
                        playback.setPaused(false)
                        updateBackgroundNotification()
                    }
                }
            },
            onStop = {
                userPaused = true
                playback.setPaused(true)
            },
        )
    }

    SideEffect {
        playback.onInterrupted = {
            userPaused = true
            if (inBackground && vm.stats.backgroundPlay) updateBackgroundNotification()
        }
    }

    LaunchedEffect(current?.id, inBackground) {
        if (inBackground && vm.stats.backgroundPlay && current != null) {
            updateBackgroundNotification()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        // Küçük pencereye geçerken uygulama duraklar ama video oynamaya devam etmeli
        if (Build.VERSION.SDK_INT >= 26 && activity?.isInPictureInPictureMode == true) {
            pipEntered = true
            return@LifecycleEventEffect
        }
        inBackground = true
        if (vm.stats.backgroundPlay && current != null && !userPaused) {
            updateBackgroundNotification()
        } else {
            playback.onHostPause()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        // Küçük pencere kapatıldı (ya da o sırada ekran kapandı): video durur
        if (pipEntered) {
            pipEntered = false
            inBackground = true
            userPaused = true
            playback.setPaused(true)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        pipEntered = false
        inBackground = false
        BackgroundPlayService.stop(context)
        playback.onHostResume()
    }

    // ---- Küçük pencere (resim içinde resim)
    val pipSupported = remember {
        Build.VERSION.SDK_INT >= 26 && context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }
    val togglePauseFromPip by rememberUpdatedState {
        if (current != null && !current.isPhoto) {
            userPaused = !userPaused
            playback.setPaused(userPaused)
        }
    }
    val nextFromPip by rememberUpdatedState {
        if (items.size > 1) {
            scope.launch {
                pagerState.scrollToPage((pagerState.settledPage + 1) % items.size)
                userPaused = false
                playback.setPaused(false)
            }
        }
    }
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                when (intent?.getIntExtra(PIP_EXTRA, 0)) {
                    PIP_PLAY_PAUSE -> togglePauseFromPip()
                    PIP_NEXT -> nextFromPip()
                }
            }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(PIP_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    DisposableEffect(activity) {
        val act = activity as? ComponentActivity ?: return@DisposableEffect onDispose { }
        val listener = Consumer<PictureInPictureModeChangedInfo> { info ->
            inPip = info.isInPictureInPictureMode
            if (inPip) pipEntered = true
        }
        act.addOnPictureInPictureModeChangedListener(listener)
        onDispose { act.removeOnPictureInPictureModeChangedListener(listener) }
    }

    // ---- Ses tuşları: Reels ekranında telefonun ses çubuğu hiç çıkmaz, her zaman bizim çubuğumuz
    // görünür. Ses tuşu önce telefonun sesini adım adım değiştirir (göstermeden); ses max iken
    // açma tuşu videoyu %20'şer %200'e kadar yükseltir, kısma tuşu önce yükseltmeyi azaltır.
    var keyBoostTick by remember { mutableIntStateOf(0) }
    /** Çubukta gösterilen toplam seviye: 0..1 telefonun sesi, 1..2 yükseltme */
    var keyLevel by remember { mutableFloatStateOf(0f) }
    val streamMax = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    // Debug testi: telefonun gerçek sesine hiç dokunmadan sahte bir ses seviyesiyle çalışır
    var fakeIndex by remember { mutableIntStateOf(streamMax) }
    val swallowedKeys = remember { mutableSetOf<Int>() }
    val onVolumeKey by rememberUpdatedState { event: KeyEvent ->
        val code = event.keyCode
        when {
            event.action == KeyEvent.ACTION_UP -> swallowedKeys.remove(code)
            event.action != KeyEvent.ACTION_DOWN -> false
            inPip || inBackground -> false
            // Kullanıcı telefonun kendi ses çubuğunu seçtiyse tuşlara hiç karışmayız
            !vm.stats.ownVolumeBar -> false
            else -> {
                val fake = MainActivity.fakeMaxVolume
                fun index() = if (fake) fakeIndex else audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                fun setIndex(i: Int) {
                    if (fake) fakeIndex = i
                    else runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, i, 0) }
                }
                val now = index()
                if (code == KeyEvent.KEYCODE_VOLUME_UP) {
                    if (muted) muted = false
                    if (now < streamMax) {
                        setIndex(now + 1)
                    } else if (vm.stats.volumeKeyBoost) {
                        val next = boostKeyUp(boost)
                        if (next >= 1f && boost < 1f) {
                            screenHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        boost = next
                    }
                } else if (boost > 0f) {
                    boost = boostKeyDown(boost)
                } else if (now > 0) {
                    setIndex(now - 1)
                }
                keyLevel = index().toFloat() / streamMax + boost
                swallowedKeys += code
                keyBoostTick++
                true
            }
        }
    }
    DisposableEffect(activity) {
        val main = activity as? MainActivity ?: return@DisposableEffect onDispose { }
        val handler: (KeyEvent) -> Boolean = { onVolumeKey(it) }
        main.volumeKeyHandler = handler
        onDispose { if (main.volumeKeyHandler === handler) main.volumeKeyHandler = null }
    }
    fun pipParams(): PictureInPictureParams? {
        if (!pipSupported || Build.VERSION.SDK_INT < 26) return null
        val item = current
        val ratio = item?.aspectRatio?.takeIf { it > 0f } ?: item?.let { playback.aspectRatios[it.id] } ?: (16f / 9f)
        val safe = ratio.coerceIn(0.42f, 2.38f) // Android 1:2,39 – 2,39:1 dışını kabul etmiyor
        val playing = item != null && !item.isPhoto && !userPaused
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational((safe * 1000).roundToInt(), 1000))
            .setActions(
                listOf(
                    pipAction(context, if (playing) R.drawable.ic_pause else R.drawable.ic_play, str(if (playing) R.string.pause else R.string.play), PIP_PLAY_PAUSE),
                    pipAction(context, R.drawable.ic_skip_next, str(R.string.next), PIP_NEXT),
                ),
            )
        // Android 12+: tam ekranda video oynarken ana ekrana dönünce kendiliğinden küçük pencereye geçer
        if (Build.VERSION.SDK_INT >= 31) builder.setAutoEnterEnabled(fullscreen && playing && !cleanup)
        return builder.build()
    }
    val pipRatioKey = current?.let { playback.aspectRatios[it.id] }
    LaunchedEffect(fullscreen, userPaused, current?.id, pipRatioKey) {
        val act = activity ?: return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= 26) pipParams()?.let { runCatching { act.setPictureInPictureParams(it) } }
    }
    val enterPip: () -> Unit = {
        val params = pipParams()
        if (params != null && Build.VERSION.SDK_INT >= 26) {
            if (userPaused) {
                userPaused = false
                playback.setPaused(false)
            }
            runCatching { activity?.enterPictureInPictureMode(params) }
        }
    }

    // ---- Uyku zamanlayıcısı: süre dolunca video durur (arka planda oynuyorsa da)
    LaunchedEffect(sleepAt) {
        if (sleepAt == 0L) return@LaunchedEffect
        val wait = sleepAt - SystemClock.elapsedRealtime()
        if (wait > 0) delay(wait)
        sleepAt = 0L
        userPaused = true
        playback.setPaused(true)
        if (inBackground && vm.stats.backgroundPlay) updateBackgroundNotification()
        chipText = str(R.string.sleep_done)
        chipTick++
    }
    val pickSleep: (Int) -> Unit = { minutes ->
        sleepMinutes = minutes
        sleepAt = if (minutes == 0) 0L else SystemClock.elapsedRealtime() + minutes * 60_000L
        chipText = if (minutes == 0) str(R.string.sleep_off) else plural(R.plurals.sleep_in, minutes, minutes)
        chipTick++
    }

    // ---- Parlaklık / ses kaydırma (yatay tam ekranda sol / sağ kenar)
    val adjust: (Int, Float) -> Unit = { side, delta ->
        adjusting = true
        if (side < 0) {
            activity?.window?.let { window ->
                // Göz parlaklığı doğrusal algılamaz: düz ölçekte üst yarıda kaydırınca ekran
                // neredeyse değişmiyor, azaltma gecikiyormuş gibi geliyordu. Parmak algısal
                // seviyeyi değiştirir, ekrana bunun ~2.2 kuvveti verilir.
                if (brightLevel < 0f) {
                    val attrs = window.attributes
                    val now = if (attrs.screenBrightness >= 0f) attrs.screenBrightness else systemBrightness(context)
                    brightLevel = now.coerceIn(0f, 1f).pow(1f / 2.2f)
                }
                brightLevel = (brightLevel + delta).coerceIn(0.05f, 1f)
                val target = brightLevel.pow(2.2f)
                val attrs = window.attributes
                if (abs(attrs.screenBrightness - target) > 0.002f) {
                    attrs.screenBrightness = target
                    window.attributes = attrs
                }
                adjustKind = -1
                adjustLevel = brightLevel
            }
        } else {
            // 0..1 telefonun ses seviyesi, 1..2 ses yükseltme (%100..%200)
            val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            if (volumeLevel < 0f) {
                volumeLevel = if (boost > 0f) 1f + boost else audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
                boostDetent = 0f
            }
            var next = volumeLevel + delta
            if (boost == 0f && next > 1f) {
                // %100'de durak: yanlışlıkla yükseltmeye geçmesin, biraz daha itmek gerekir
                if (volumeLevel < 1f) {
                    screenHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    boostDetent = 0f
                }
                boostDetent += next - maxOf(volumeLevel, 1f)
                next = if (boostDetent > BOOST_DETENT) 1f + (boostDetent - BOOST_DETENT) else 1f
            } else if (next <= 1f) {
                boostDetent = 0f
            }
            volumeLevel = next.coerceIn(0f, 2f)
            val index = (volumeLevel.coerceAtMost(1f) * max).roundToInt()
            if (index != audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)) {
                runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, index, 0) }
            }
            boost = (volumeLevel - 1f).coerceIn(0f, 1f)
            if (index > 0 && muted) muted = false
            adjustKind = 1
            adjustLevel = volumeLevel
        }
    }
    val adjustEnd: () -> Unit = {
        adjusting = false
        volumeLevel = -1f
        brightLevel = -1f
    }
    LaunchedEffect(adjusting) {
        if (!adjusting && adjustKind != 0) {
            delay(700)
            adjustKind = 0
        }
    }

    fun actionsFor(item: VideoItem, active: Boolean): ReelActions = ReelActions(
        onAdjust = adjust,
        onAdjustEnd = adjustEnd,
        onZoomBy = { delta -> videoZoom = (videoZoom + delta).coerceIn(0f, 1f) },
        onZoomEnd = {
            videoZoom = snapZoom(videoZoom)
            if ((videoZoom == 0f || videoZoom == 1f) && videoZoom != lastZoomEnd) {
                chipText = str(if (videoZoom == 1f) R.string.zoom_fill else R.string.zoom_fit)
                chipTick++
            }
            lastZoomEnd = videoZoom
        },
        onTogglePause = {
            if (active && !item.isPhoto) {
                userPaused = !userPaused
                playback.setPaused(userPaused)
            }
        },
        onSpeedHold = { holding ->
            if (active && !item.isPhoto) {
                if (holding && userPaused) {
                    userPaused = false
                    playback.setPaused(false)
                }
                fastForward = holding
            }
        },
        onRewindHold = { holding ->
            if (active && !item.isPhoto) {
                if (holding && userPaused) {
                    userPaused = false
                    playback.setPaused(false)
                }
                rewind = holding
            }
        },
        onClearHold = { holding ->
            if (active) {
                if (hideUi) {
                    // Sade tam ekranda ortaya basılı tutmak düğmeleri geri getirir
                    if (holding) hideUi = false
                } else {
                    clearView = holding
                }
            }
        },
        onDoubleTapLike = { vm.like(item) },
        onToggleLike = { vm.toggleLike(item) },
        onRemoveOneLike = {
            vm.removeOneLike(item)
            chipText = str(R.string.like_undone)
            chipTick++
        },
        onClearLikes = { pendingClearLikes = item },
        onShare = { shareVideo(context, item) },
        onLock = {
            locked = true
            clearView = false
            lockHintTick++
        },
        onToggleMute = { muted = !muted },
        onToggleBoost = {
            boost = if (boost > 0f) 0f else 1f
            if (boost > 0f && muted) muted = false
            chipText = str(if (boost > 0f) R.string.boost_on else R.string.boost_off)
            chipTick++
        },
        // "Şununla aç" ile gelen, galeride olmayan dosya: listeler ve favoriler galeriye bağlı
        onAddToList = {
            if (item.inGallery) {
                addToListItem = item
            } else {
                chipText = str(R.string.not_in_gallery)
                chipTick++
            }
        },
        onToggleFavorite = onToggleFavorite@{
            if (!item.inGallery) {
                chipText = str(R.string.not_in_gallery)
                chipTick++
                return@onToggleFavorite
            }
            val favorite = !vm.isFavorite(item)
            MediaActions.favoriteRequest(context, listOf(item), favorite)?.let { request ->
                pendingFavorite = item to favorite
                favoriteLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
            }
        },
        onInfo = { infoItem = item },
        onSeek = { fraction -> playback.seekTo(item, fraction) },
        onSeekBy = { deltaMs -> if (active) playback.seekBy(item, deltaMs) },
        onStepFrame = { forward -> if (active) playback.stepFrame(item, forward) },
        onPickSpeed = { picked ->
            speed = picked
            chipText = str(R.string.speed_x, formatSpeed(picked))
            chipTick++
        },
        onPickSleep = pickSleep,
        onToggleAutoNext = {
            // Hap ne gösteriyorsa onun tersi: elle gelinen fotoğrafta dokununca akış buradan başlar
            val newValue = !movesOnByItself(item.isPhoto, vm.stats.autoAdvance, item.id == flowId)
            if (newValue && item.isPhoto) flowId = item.id
            if (newValue != vm.stats.autoAdvance) vm.stats.updateAutoAdvance(newValue)
            chipText = str(if (newValue) R.string.auto_next_on else R.string.auto_next_off)
            chipTick++
        },
        onPip = enterPip,
        onAbLoop = {
            if (active) {
                playback.cycleAbLoop(item)
                val ab = playback.abLoop
                val b = ab?.second
                chipText = when {
                    ab == null -> str(R.string.ab_off)
                    b == null -> str(R.string.ab_a_set, formatDuration(ab.first))
                    else -> str(R.string.ab_range, formatDuration(ab.first), formatDuration(b))
                }
                chipTick++
            }
        },
        onTrim = {
            if (active) {
                trimTarget = item
                // Kırparken video durur (kodlayıcı ile oynatıcı aynı anda yorulmasın)
                userPaused = true
                playback.setPaused(true)
            }
        },
        onSaveFrame = {
            val position = playback.positionOf(item)
            if (active && position != null) {
                chipText = str(R.string.frame_saving)
                chipTick++
                scope.launch {
                    val saved = saveFrameAsPhoto(context, item, position)
                    chipText = str(if (saved != null) R.string.frame_saved else R.string.frame_failed)
                    chipTick++
                }
            }
        },
        onDelete = if (deleting) {
            {
                if (deleteMode && (vm.isLiked(item) || vm.isFavorite(item))) pendingProtected = item else markItem(item)
            }
        } else {
            null
        },
        onDeleteMode = if (!deleting && album.id != Album.EXTERNAL) {
            {
                vm.enterDeleteMode()
                chipText = str(R.string.swipe_left_to_delete)
                chipTick++
            }
        } else {
            null
        },
    )

    // Ölçüler ekrandan değil pencereden: yatay tam ekran, bölünmüş ekran ve küçük pencere aynı kurallarla
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        // Tam dp'ye yuvarlanır: tam ekrana geçerken çubuklar kayarken her karede yeni ölçü üretilmesin
        val heightDp = maxHeight.value.roundToInt()
        val insets = WindowInsets.safeDrawing.asPaddingValues()
        val topInsetDp = insets.calculateTopPadding().value.roundToInt()
        val bottomInsetDp = insets.calculateBottomPadding().value.roundToInt()
        val metrics = remember(heightDp) { playerMetrics(playerDensity(heightDp.toFloat())) }
        val railBudget = railBudgetDp(heightDp.toFloat(), topInsetDp.toFloat(), bottomInsetDp.toFloat(), metrics)
        // Video ve foto sütunları ayrı sığdırılır; her sayfa kendi öğesininkini, ⋮ menüsü açıldığı öğeninkini kullanır
        val videoFit = remember(heightDp, topInsetDp, bottomInsetDp, deleting) {
            fitRail(railActions(false, deleting), railBudget, metrics)
        }
        val photoFit = remember(heightDp, topInsetDp, bottomInsetDp, deleting) {
            fitRail(railActions(true, deleting), railBudget, metrics)
        }

        val maxPreviewDp = minOf(140f, maxHeight.value * 0.30f)

        // Dokunur dokunmaz 120 Hz: kaydırmanın ilk anı da akıcı olsun
        HighRefreshDuringTouch(scrolling = { pagerState.isScrollInProgress }) {
            VerticalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = !locked && !inPip && !photoZoom.zoomed,
                beyondViewportPageCount = 1,
                key = { items[it].id },
            ) { index ->
                val item = items[index]
                val active = index == page

                ReelPage(
                    item = item,
                    active = active,
                    player = playback.players[item.id],
                    vlc = playback.vlc?.takeIf { playback.vlcViewItemId == item.id },
                    aspectRatio = item.aspectRatio.takeIf { it > 0f } ?: playback.aspectRatios[item.id] ?: 0f,
                    // Hazırda bekleyen komşu, kaydırırken küçük resmiyle görünür: bazı videoların
                    // ilk karesi simsiyah (kararmadan açılan kurgular), küçük resim daha iyi duruyor
                    firstFrameShown = active && item.id in playback.renderedIds,
                    error = playback.error?.takeIf { it.first == item.id }?.second,
                    paused = active && userPaused,
                    clearView = active && (clearView || inPip || locked || hideUi || photoZoom.zoomed),
                    fullscreen = fullscreen,
                    maxPreviewDp = maxPreviewDp,
                    zoom = { if (fullscreen) videoZoom else 0f },
                    photoZoom = photoZoom.takeIf { active && item.isPhoto && !locked && !inPip },
                    gesturesEnabled = fullscreen && !locked && !inPip,
                    // Sayfa başına bir kez üretilir: her yeniden çizimde yeni nesne gelirse ReelPage atlanamaz.
                    // actionsFor yalnızca State temsilcileri, kararlı nesneler ve item/active/deleting/deleteMode okur.
                    actions = remember(item, active, deleting, deleteMode) { actionsFor(item, active) },
                    leftHoldAction = vm.stats.leftHoldAction,
                    rightHoldAction = vm.stats.rightHoldAction,
                    liked = vm.isLikedNow(item),
                    likes = vm.likesOf(item),
                    favorite = vm.isFavorite(item),
                    ordinal = watchOrdinal(vm.viewsOf(item), viewCountedId == item.id),
                    muted = muted,
                    boost = boost,
                    speed = speed,
                    sleepAt = sleepAt,
                    abLoop = playback.abLoop.takeIf { active },
                    metrics = metrics,
                    railFit = if (item.isPhoto) photoFit else videoFit,
                    deleteNeedsConfirm = deleteMode && (vm.isLiked(item) || vm.isFavorite(item)),
                    next = items.getOrNull(index + 1),
                    nextNumber = index + 2,
                    deleting = deleting,
                    // Kayarken giden sayfanın hapı da "Otomatik" kalır
                    autoNext = movesOnByItself(item.isPhoto, vm.stats.autoAdvance, item.id == flowId || advancingTo == index + 1),
                )
            }
        }

        if (deleting && items.isEmpty()) {
            Text(
                str(R.string.no_more_videos),
                color = Makara.Cream.copy(alpha = 0.7f),
                fontSize = 16.sp,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        AnimatedVisibility(
            visible = !clearView && !inPip && !locked && !hideUi && !photoZoom.zoomed,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            TopBar(
                // Sayaç sayfa oturunca değişir (kaydırırken titremez)
                position = if (current != null) page + 1 else 0,
                total = items.size,
                albumName = current?.let { vm.albumNameOf(it) }?.takeIf { it.isNotBlank() } ?: album.name,
                fullscreen = fullscreen,
                metrics = metrics,
                menuOpen = menuOpen,
                onMenu = {
                    // ⋮'ye basıldığı andaki öğe tutulur: menü açıkken sayfa arkada değişse de
                    // (otomatik geçiş) menü ve alt listeleri (sıra, hız, uyku) o öğe için çalışır
                    menuItem = current
                    menuPage = null
                    menuOpen = current != null
                },
                onBack = leave,
                onToggleFullscreen = { fullscreen = !fullscreen },
                onHideUi = {
                    hideUi = true
                    chipText = str(R.string.clean_view_hint)
                    chipTick++
                },
            )
        }

        if (locked && !inPip) {
            LockOverlay(
                hintTick = lockHintTick,
                onUnlock = {
                    locked = false
                    chipText = str(R.string.unlocked)
                    chipTick++
                },
                onShowHint = { lockHintTick++ },
            )
        }

        if (adjustKind != 0 && !inPip) {
            AdjustIndicator(
                brightness = adjustKind < 0,
                level = adjustLevel,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        if (!inPip) {
            BoostKeyIndicator(
                level = keyLevel,
                tick = keyBoostTick,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }

        if (deleteMode && !photoZoom.zoomed && !clearView && !inPip && !hideUi && !locked) {
            DeleteModeHeader(
                filter = vm.deleteFilter,
                onPickFilter = { filter ->
                    val index = vm.toggleDeleteFilter(filter, current?.id)
                    if (vm.deleteFilter != null && items.size <= 1) {
                        chipText = str(R.string.filter_none_match)
                        chipTick++
                    }
                    scope.launch {
                        withFrameNanos { }
                        if (pagerState.currentPage != index) pagerState.scrollToPage(index)
                    }
                },
                onExit = { requestExitDeleteMode() },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(top = (metrics.topBarDp + 4).dp),
            )
        }

        if (deleting && vm.cleanupMarked.isNotEmpty() && !photoZoom.zoomed && !clearView && !inPip && !hideUi) {
            CleanupBar(
                count = vm.cleanupMarked.size,
                bytes = vm.cleanupMarked.sumOf { it.sizeBytes },
                onUndo = {
                    // Geri alınan video ekrandaki yere konur; kaydırıcı ekrandaki videoyu yerinde
                    // tutmaya çalıştığı için o sayfaya açıkça gidilir (yoksa ekranda başka video kalır)
                    val index = pagerState.settledPage
                    vm.undoLastMark(index)
                    scope.launch {
                        // Kaydırıcı yeni listeyi bir kare sonra ölçüyor ve o zaman ekrandakini bir
                        // sonraki sayfaya itiyor; ölçtükten sonra geri alınan videoya git
                        withFrameNanos { }
                        if (pagerState.currentPage != index) pagerState.scrollToPage(index)
                    }
                },
                onDelete = { trashMarked(thenLeave = false) },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(top = (metrics.topBarDp + if (deleteMode) 94 else 4).dp),
            )
        }

        AnimatedVisibility(
            visible = !inPip && (fastForward || rewind || chipVisible),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                // Üst çubuk yüksekliği yoğunluğa göre değişir (56 dp'ye göre kaydır)
                .padding(top = ((if (deleteMode) 210 else if (cleanup) 124 else 64) + metrics.topBarDp - 56).dp),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Makara.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 2× ileri / geri: çizilmiş çift ok + Big Shoulders yazı (eskiden emojili metindi)
                if (fastForward || rewind) {
                    SeekChevrons(forward = fastForward, phase = null, modifier = Modifier.size(width = 22.dp, height = 12.dp), count = 2)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    when {
                        fastForward -> str(R.string.ff_badge)
                        rewind -> str(R.string.rew_badge)
                        else -> chipText
                    },
                    style = if (fastForward || rewind) MakaraType.Counter.copy(fontSize = 16.sp) else MakaraType.Label,
                    color = if (fastForward || rewind) Makara.Amber else Makara.Cream,
                )
            }
        }

        // İlk açılışta hareketleri öğreten ipuçları; bu oturumda biterse de ekrandaki sönerek kaybolur
        if (teaching) {
            PlayerHints(
                item = current,
                allowed = !deleting && !inPip && !locked && !hideUi && !menuOpen && !clearView && !photoZoom.zoomed && !inBackground,
                scrolling = { pagerState.isScrollInProgress },
                pick = { item, swiped -> nextHint(if (swiped) vm.stats.hintsSeen + PlayerHint.SWIPE else vm.stats.hintsSeen, item.isPhoto, vm.stats.rightHoldAction == EdgeHoldAction.FAST_FORWARD) },
                done = { hint, item ->
                    when (hint) {
                        PlayerHint.SWIPE -> false // kaydırınca video değişir, ipucu onunla gider
                        PlayerHint.LIKE -> vm.isLikedNow(item)
                        PlayerHint.SPEED -> fastForward
                    }
                },
                onSeen = vm.stats::markHintSeen,
            )
        }

        menuItem?.let { item ->
            val itemActive = item.id == current?.id
            PlayerMenu(
                open = menuOpen && !inPip && !locked,
                page = menuPage,
                onPage = { menuPage = it },
                onDismiss = { menuOpen = false },
                state = PlayerMenuState(
                    isPhoto = item.isPhoto,
                    favorite = vm.isFavorite(item),
                    likes = vm.likesOf(item),
                    muted = muted,
                    boost = boost,
                    speed = speed,
                    sleepAt = sleepAt,
                    sleepMinutes = sleepMinutes,
                    pipSupported = pipSupported,
                    abLoop = playback.abLoop.takeIf { itemActive },
                ),
                actions = actionsFor(item, itemActive),
                sortOrder = if (deleting) null else vm.sortOrder,
                onPickSort = { order ->
                    val index = vm.setSortOrder(order, item.id)
                    chipText = order.title
                    chipTick++
                    scope.launch { pagerState.scrollToPage(index) }
                },
                overflow = (if (item.isPhoto) photoFit else videoFit).overflow,
            )
        }

        if (askBeforeLeaving) {
            val marked = vm.cleanupMarked
            AlertDialog(
                onDismissRequest = { askBeforeLeaving = false },
                title = { Text(str(R.string.pending_delete_title)) },
                text = {
                    Text(
                        str(R.string.pending_delete_body, plural(R.plurals.n_videos, marked.size, formatCount(marked.size)), formatSize(marked.sumOf { it.sizeBytes })),
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        askBeforeLeaving = false
                        if (deleteMode) trashMarked(thenLeave = false, thenExitMode = true) else trashMarked(thenLeave = true)
                    }) { Text(str(R.string.delete)) }
                },
                dismissButton = {
                    TextButton(onClick = {
                        askBeforeLeaving = false
                        if (deleteMode) {
                            exitDeleteMode()
                        } else {
                            vm.clearCleanupMarks()
                            onBack()
                        }
                    }) { Text(str(R.string.exit_without_delete)) }
                },
            )
        }

        pendingProtected?.let { item ->
            AlertDialog(
                onDismissRequest = { pendingProtected = null },
                containerColor = appColors.card,
                titleContentColor = appColors.textPrimary,
                textContentColor = appColors.textSecondary,
                title = { Text(str(R.string.protected_mark_title), fontWeight = FontWeight.Bold) },
                text = { Text(str(R.string.protected_mark_body)) },
                dismissButton = {
                    TextButton(onClick = { pendingProtected = null }) {
                        Text(str(R.string.cancel), color = appColors.textSecondary)
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        pendingProtected = null
                        markItem(item)
                    }) { Text(str(R.string.mark_anyway), color = Makara.Error) }
                },
            )
        }

        pendingClearLikes?.let { item ->
            AlertDialog(
                onDismissRequest = { pendingClearLikes = null },
                containerColor = appColors.card,
                titleContentColor = appColors.textPrimary,
                textContentColor = appColors.textSecondary,
                title = { Text(str(R.string.remove_all_likes_q), fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        str(if (item.isPhoto) R.string.remove_likes_body_photo else R.string.remove_likes_body_video, formatCount(vm.likesOf(item)))
                    )
                },
                dismissButton = {
                    TextButton(onClick = { pendingClearLikes = null }) {
                        Text(str(R.string.cancel), color = appColors.textSecondary)
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            vm.clearLikes(item)
                            pendingClearLikes = null
                            chipText = str(R.string.likes_removed)
                            chipTick++
                        }
                    ) {
                        Text(str(R.string.remove), color = Makara.Error, fontWeight = FontWeight.Bold)
                    }
                },
            )
        }

        trimTarget?.let { item ->
            // Gizli klasördeki videonun kopyası da gizli kalır: ayrı klasöre yazılır, o klasör gizlenir
            val hiddenSource = item.albumId in vm.stats.hiddenAlbums
            TrimDialog(
                item = item,
                hidden = hiddenSource,
                onSaved = { _, bucketId ->
                    trimTarget = null
                    if (hiddenSource && bucketId != null && bucketId !in vm.stats.hiddenAlbums) {
                        vm.hideAlbum(bucketId)
                    }
                    chipText = str(R.string.new_video_saved)
                    chipTick++
                    vm.reloadVideos()
                },
                onDismiss = { trimTarget = null },
            )
        }

        infoItem?.let { item ->
            VideoInfoDialog(
                item = item,
                views = vm.viewsOf(item),
                likes = vm.likesOf(item),
                favorite = vm.isFavorite(item),
                onDismiss = { infoItem = null },
            )
        }
        addToListItem?.let { item ->
            AddToPlaylistDialog(vm = vm, item = item, onDismiss = { addToListItem = null })
        }
    }
}

/** Video bitince sıradakine geçiş animasyonu; video bu sırada zaten oynuyor */
private const val AUTO_ADVANCE_SLIDE_MS = 220

/** Otomatik geçişte bir fotoğrafın ekranda kaldığı süre */
private const val PHOTO_DWELL_MS = 5_000L

private const val PIP_ACTION = "com.celtikarda.galerireels.PIP"

private const val PIP_EXTRA = "pip"

private const val PIP_PLAY_PAUSE = 1

private const val PIP_NEXT = 2

/** Küçük penceredeki düğme (oynat / durdur, sonraki); basılınca ReelsScreen'deki alıcıya gider */
@androidx.annotation.RequiresApi(26)
private fun pipAction(context: Context, icon: Int, title: String, code: Int): RemoteAction {
    val intent = Intent(PIP_ACTION).setPackage(context.packageName).putExtra(PIP_EXTRA, code)
    val pending = PendingIntent.getBroadcast(context, code, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    return RemoteAction(SystemIcon.createWithResource(context, icon), title, title, pending)
}

/** Sistemin şu anki parlaklığı (0..1), uygulama kendi parlaklığını henüz ayarlamadıysa */
private fun systemBrightness(context: Context): Float {
    val value = runCatching { Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) }.getOrDefault(128)
    return (value / 255f).coerceIn(0.01f, 1f)
}

/** Kaydırarak ayarlanan parlaklığı bırakır; ekran sistemin parlaklığına döner */
private fun resetBrightness(activity: Activity) {
    val window = activity.window ?: return
    val attrs = window.attributes
    if (attrs.screenBrightness != WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE) {
        attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        window.attributes = attrs
    }
}

private fun shareVideo(context: Context, item: VideoItem) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = item.mimeType ?: if (item.isPhoto) "image/*" else "video/*"
        putExtra(Intent.EXTRA_STREAM, item.uri)
        clipData = ClipData.newRawUri(null, item.uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, str(R.string.share)))
}

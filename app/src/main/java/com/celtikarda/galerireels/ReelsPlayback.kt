package com.celtikarda.galerireels

import android.content.Context
import android.content.pm.ApplicationInfo
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.util.EventLogger
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoFrameMetadataListener
import androidx.media3.exoplayer.video.VideoRendererEventListener
import androidx.media3.extractor.DefaultExtractorsFactory
import android.os.Handler
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Reels ekranının oynatma tarafı.
 *
 * Ekrandaki video ile bir önceki ve bir sonraki video ayrı ExoPlayer'larda hazırlanır; komşular
 * ilk karelerinde bekler, kaydırınca video beklemeden başlar. Telefonun çözücülerinin
 * kaldıramadığı videolar (ör. 1440x1600@60) VLC ile oynatılır; VLC tek kopyadır, sadece
 * ekrandaki video için kullanılır ve ekran açılırken arka planda hazırlanır.
 */
@OptIn(UnstableApi::class)
class ReelsPlayback(
    context: Context,
    private val scope: CoroutineScope,
    /** Ekrandaki video bir kez izlendi sayıldı (bkz. [countViews]) */
    private val onViewed: (VideoItem) -> Unit,
    /** Video kaldığı yerden ([ResumeStore]) başladı; konum ms */
    private val onResumed: (VideoItem, Long) -> Unit,
    /** VLC bu videoyu çözmeye yetişemiyor (kare kaybı yüksek); oturumda video başına bir kez */
    private val onTooHeavy: (VideoItem) -> Unit = {},
    /** "Bitince sonrakine geç" açıkken ekrandaki video bitti; sıradaki yoksa false döner ve video başa sarar */
    private val onEnded: () -> Boolean,
) {

    /** Video dışarıdan durduruldu (başka uygulama ses açtı, kulaklık çıktı); ekran da "duruyor" bilmeli */
    var onInterrupted: () -> Unit = {}

    private val appContext = context.applicationContext
    private val vlcFocus = AudioFocus(appContext, onLost = ::interrupted, onSuspend = ::applyPlaying)
    private val resume = ResumeStore(appContext)
    // önceki, ekrandaki, sonraki
    private val slots = List(3) { PlayerSlot(createPlayer(appContext)) }

    /** Video id → onu hazırlayan oynatıcı */
    var players by mutableStateOf(emptyMap<Long, ExoPlayer>())
        private set
    /** İlk karesi ekrana çizilmiş videolar; bunların küçük resmi kaldırılır */
    var renderedIds by mutableStateOf(emptySet<Long>())
        private set
    /** Galerinin boyutunu bilmediği videolar için oynatıcının söylediği en / boy */
    var aspectRatios by mutableStateOf(emptyMap<Long, Float>())
        private set
    var vlc by mutableStateOf<VlcEngine?>(null)
        private set
    /** Şu an VLC ile oynayan video */
    var vlcItemId by mutableStateOf<Long?>(null)
        private set
    /**
     * VLC'nin görüntü yüzeyinin durduğu sayfanın videosu. Video değişince yüzey hemen kaldırılmaz:
     * Android yüzeyi kaldırırken VLC'nin onu bırakmasını ana iş parçacığında bekliyor, VLC o sırada
     * daha duruyorsa kaydırmanın sonunda ekran 40–120 ms donuyordu. Yüzey VLC durduktan sonra kalkar.
     */
    var vlcViewItemId by mutableStateOf<Long?>(null)
        private set
    /** Oynatılamayan video → kullanıcıya gösterilecek açıklama */
    var error by mutableStateOf<Pair<Long, String>?>(null)
        private set
    /** A-B tekrarı: A noktası ve (işaretlendiyse) B noktası, ms. Video değişince kapanır. */
    var abLoop by mutableStateOf<Pair<Long, Long?>?>(null)
        private set

    private var current: VideoItem? = null
    private var neighbors: List<VideoItem> = emptyList()
    /** Kullanıcı dokunup durdurdu */
    private var paused = false
    /** Uygulama arka plana geçti */
    private var hostPaused = false
    private var muted = false
    /** "Bu video telefon için ağır" uyarısı gösterilen videolar */
    private val heavyWarned = mutableSetOf<Long>()
    /** Kısık sesli videolar için %200 ses yükseltme */
    private var boost = 0f
    /** Ses dengeleme (bkz. [PlayerSlot.updateNormalize]) */
    private var normalize = false
    /** Oynatma hızı: menüden seçilen hız ya da uzun basılı tutunca 2x */
    private var speed = 1f
    /** Video bitince başa sarmak yerine sıradakine geçilir */
    private var autoAdvance = false
    // VLC videoyu kendisi başa sarıyor; bitişi konumun sondan başa dönmesinden anlarız
    private var loopItemId: Long? = null
    private var lastLoopPositionMs = 0L
    /** Uzun basılı tutunca 2x hızda geriye sarma */
    private var rewinding = false
    private var rewindJob: Job? = null
    private var released = false
    private var arrangeJob: Job? = null
    private var vlcRequested = false
    /** VLC bu cihazda açılamadı; VLC gerektiren videolar hata mesajı gösterir */
    private var vlcFailed = false

    // İzlenme sayımı: hangi video, bu oynatmada sayıldı mı, son bakılan konum
    private var viewItemId: Long? = null
    private var viewCounted = false
    private var lastPositionMs = 0L
    /** Bu oynatmada gerçekten oynayan süre (sarma ile atlanan kısım hariç) */
    private var watchedMs = 0L

    init {
        scope.launch {
            while (true) {
                delay(250)
                countViews()
            }
        }
        scope.launch {
            while (true) {
                delay(50)
                checkLoop()
            }
        }
    }

    /** Sayfa oturunca çağrılır: [current] oynar, [neighbors] (önce sıradaki) ilk karesinde bekler. */
    fun show(current: VideoItem?, neighbors: List<VideoItem>) {
        if (current?.id != this.current?.id) {
            savePosition()
            paused = false
            error = null
            abLoop = null
            setRewinding(false)
            current?.let { OpenTimer.start(it.id) }
        }
        this.current = current
        this.neighbors = neighbors
        arrange()
    }

    fun setPaused(paused: Boolean) {
        this.paused = paused
        applyPlaying()
    }

    fun setMuted(muted: Boolean) {
        this.muted = muted
        slots.forEach {
            it.player.volume = if (muted || MainActivity.testMuted) 0f else 1f
            it.updateBoost()
            it.updateNormalize()
        }
        vlc?.setMuted(muted)
    }

    /** Ses yükseltme seviyesi: 0 = normal (%100), 1 = %200; arası kademeli */
    fun setBoost(level: Float) {
        val clamped = level.coerceIn(0f, 1f)
        if (clamped == boost) return
        boost = clamped
        slots.forEach { it.updateBoost() }
        vlc?.setBoost(clamped)
    }

    fun setNormalize(normalize: Boolean) {
        this.normalize = normalize
        slots.forEach {
            it.updateNormalize()
            it.updateBoost()
        }
        vlc?.setNormalize(normalize)
    }

    fun setSpeed(speed: Float) {
        if (this.speed == speed) return
        this.speed = speed
        // Sadece ekrandaki oynatıcı 2x hız ister; komşular da isterse donanım çözücünün
        // toplam kare/saniye bütçesi bölünür ve yüksek kaliteli videolar 2x'te takılır
        slots.forEach { it.updateSpeed() }
        vlc?.setSpeed(speed)
    }

    fun setRewinding(rewinding: Boolean) {
        if (this.rewinding == rewinding) return
        this.rewinding = rewinding
        rewindJob?.cancel()
        rewindJob = null
        slots.forEach { it.updateScrubbing() }
        vlc?.setScrubbing(rewinding)
        applyPlaying()
        if (rewinding) {
            rewindJob = scope.launch {
                var lastTickMs = SystemClock.uptimeMillis()
                var targetPosMs: Long? = null
                while (true) {
                    // VLC ana kareye atlıyor; daha sık sarınca ana kare çözülüp ekrana çıkmadan
                    // yeni sarma geliyor. ExoPlayer'ın sarma (scrubbing) modu sık sarmayı kaldırıyor.
                    delay(if (vlcItemId != null && vlcItemId == current?.id) 250 else 60)
                    val item = current ?: break
                    val now = SystemClock.uptimeMillis()
                    val elapsedMs = (now - lastTickMs).coerceIn(1L, 500L)
                    lastTickMs = now
                    val stepMs = elapsedMs * 2L
                    if (vlcItemId == item.id) {
                        val engine = vlc ?: continue
                        // VLC geri sarma sırasında oynamaya devam ediyor (duraklatılınca atlanan
                        // kare ekrana çıkmıyor); hedef konum kendi saatimizle 2x geriye gider
                        val basePos = targetPosMs ?: engine.timeMs
                        val nextPos = (basePos - stepMs).coerceAtLeast(0L)
                        targetPosMs = nextPos
                        if (nextPos != basePos) engine.seekFast(nextPos)
                    } else {
                        val player = players[item.id] ?: continue
                        val basePos = targetPosMs ?: player.currentPosition
                        val nextPos = (basePos - stepMs).coerceAtLeast(0L)
                        targetPosMs = nextPos
                        if (nextPos != basePos) {
                            player.seekTo(nextPos)
                        }
                    }
                }
            }
        }
    }

    fun setAutoAdvance(autoAdvance: Boolean) {
        this.autoAdvance = autoAdvance
        slots.forEach { it.updateRepeat() }
    }

    fun onHostPause() {
        savePosition()
        hostPaused = true
        applyPlaying()
    }

    fun onHostResume() {
        hostPaused = false
        applyPlaying()
    }

    /** İlerleme çubuğundan sarma: [fraction] 0..1 */
    fun seekTo(item: VideoItem, fraction: Float) {
        if (vlcItemId == item.id) {
            vlc?.seek(fraction)
        } else {
            players[item.id]?.let { player ->
                val duration = player.duration
                if (duration > 0) player.seekTo((duration * fraction).toLong())
            }
        }
    }

    /** Videonun şu anki konumu (ms); oynatıcısı yoksa null */
    fun positionOf(item: VideoItem): Long? = when {
        vlcItemId == item.id -> vlc?.timeMs
        else -> players[item.id]?.currentPosition
    }

    /** Tam olarak [ms]'ye sarar (videonun sonunu geçmez) */
    fun seekToMs(item: VideoItem, ms: Long) {
        val end = item.durationMs.takeIf { it > 0 }?.let { it - 250 } ?: Long.MAX_VALUE
        val target = ms.coerceAtMost(end).coerceAtLeast(0L)
        if (vlcItemId == item.id) vlc?.seekTo(target) else players[item.id]?.seekTo(target)
    }

    /** Çift dokunarak ±10 sn gibi göreli sarma */
    fun seekBy(item: VideoItem, deltaMs: Long) {
        val position = positionOf(item) ?: return
        seekToMs(item, position + deltaMs)
    }

    /**
     * Durdurulmuş videoda bir kare ileri / geri. ExoPlayer'da ileri: video sessizce oynatılıp
     * sıradaki kare ekrana çizilince durdurulur (sarma gibi anahtar kareden yeniden çözmez, anında).
     * Geri: ekrandaki karenin gerçek zamanından bir önceki kareye tam sarılır.
     */
    fun stepFrame(item: VideoItem, forward: Boolean) {
        val slot = slots.firstOrNull { it.itemId == item.id }
        if (slot != null && vlcItemId != item.id) {
            if (forward) slot.stepForward() else slot.stepBackward()
            return
        }
        val frameMs = (1000f / 30f).roundToLong()
        seekBy(item, if (forward) frameMs else -frameMs)
    }

    /**
     * A-B tekrarında bir adım: kapalıysa A'yı, A varsa B'yi işaretler (B, A'dan önceyse ikisi yer
     * değiştirir), ikisi de varsa kapatır.
     */
    fun cycleAbLoop(item: VideoItem) {
        val position = positionOf(item) ?: return
        val ab = abLoop
        abLoop = when {
            ab == null -> position to null
            ab.second == null -> {
                val a = minOf(ab.first, position)
                val b = maxOf(ab.first, position)
                // Neredeyse aynı nokta: B sayılmaz, A yeniden işaretlenir
                if (b - a < 300) position to null else a to b
            }
            else -> null
        }
        abLoop?.let { (a, b) -> if (b != null) seekToMs(item, a) }
    }

    fun release() {
        savePosition()
        released = true
        arrangeJob?.cancel()
        rewindJob?.cancel()
        // Video karesine dönerken ekran donuyordu: ExoPlayer.release() çözücü kapanana kadar ana iş
        // parçacığını bekletir (video başına 50-180 ms). Çözücü başka iş parçacığında kapanırken de büyük
        // tamponlarını geri verir ve o anda ana ekranı kuran iş parçacığı bellek beklerdi (40 ms'lik iki
        // duraklama). Bu yüzden kapanışta yalnızca susulur; çözücü hareket bitince bırakılır (stop
        // beklemez), oynatıcı da ondan sonra kapatılır.
        slots.forEach { it.silence() }
        vlcFocus.release()
        val main = Handler(android.os.Looper.getMainLooper())
        main.postDelayed({
            slots.forEach { slot ->
                slot.releaseEnhancer()
                slot.player.stop()
            }
        }, STOP_AFTER_CLOSE_MS)
        main.postDelayed({ slots.forEach { it.player.release() } }, RELEASE_AFTER_CLOSE_MS)
        vlc?.release()
        vlc = null
    }

    /** Ekrandaki uzun videonun konumunu kaydeder; bir dahaki açılışta oradan devam eder */
    private fun savePosition() {
        val item = current ?: return
        if (item.isPhoto) return
        val position = positionOf(item) ?: return
        resume.save(item, position)
    }

    /**
     * Kaldığı yerden açılan VLC videosu sona geldi (bkz. VlcEngine.onEndReached). Otomatik geçiş
     * açıksa doğrudan sıradakine geçilir: video önce başa sarılıp ilk karesi bir an görünmez.
     * true dönerse VLC başa sarmaz.
     */
    private fun onVlcEndReached(): Boolean {
        if (released || !autoAdvance || abLoop != null) return false
        val item = current ?: return false
        if (vlcItemId != item.id) return false
        // [checkLoop] aynı bitişi bir daha görüp ikinci kez geçmesin (bir video atlanırdı)
        lastLoopPositionMs = 0L
        if (appContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            android.util.Log.i("GaleriDevam", "vlc bitti: video=${item.id} → sıradakine geçiliyor")
        }
        return onEnded()
    }

    /** A-B tekrarında B'ye gelince A'ya döner; VLC'de video bitince (başa sarınca) [onEnded] */
    private fun checkLoop() {
        if (released) return
        val item = current ?: return
        if (item.isPhoto || rewinding) return
        val position = positionOf(item) ?: return
        if (item.id != loopItemId) {
            loopItemId = item.id
            lastLoopPositionMs = position
        }
        val ab = abLoop
        val b = ab?.second
        if (ab != null && b != null && position >= b) {
            seekToMs(item, ab.first)
        } else if (autoAdvance && vlcItemId == item.id && item.durationMs > 0 &&
            position < 1000 && lastLoopPositionMs > item.durationMs - 1500
        ) {
            // VLC zaten başa sardı; sıradaki yoksa öylece devam eder
            onEnded()
        }
        lastLoopPositionMs = position
    }

    /**
     * Video bir oynatmada 5 saniye (5 saniyeden kısaysa %80'i) izlenince bir izlenme sayılır.
     * Video bitip başa sarınca yeni oynatma başlar ve tekrar sayılır. Durdurulmuş videonun konumu
     * ilerlemediği için sayılmaz.
     */
    private fun countViews() {
        if (released) return
        val item = current ?: return
        if (item.id != viewItemId) {
            viewItemId = item.id
            viewCounted = false
            lastPositionMs = 0L
            watchedMs = 0L
        }
        if (item.isPhoto) {
            if (!paused && !hostPaused) watchedMs += 250L
            if (!viewCounted && watchedMs >= 1_500L) {
                viewCounted = true
                onViewed(item)
            }
            return
        }
        val position = when {
            vlcItemId == item.id -> vlc?.timeMs
            else -> players[item.id]?.currentPosition
        } ?: return
        if (rewinding) {
            lastPositionMs = position
            return
        }
        val delta = position - lastPositionMs
        if (position < lastPositionMs - 500 && position < 1500) {
            // Video başa sardı: yeni oynatma (çubuktan ortalara geri sarmak yeni izlenme sayılmaz)
            viewCounted = false
            watchedMs = position
        } else if (delta in 1..2200) {
            // Normal ya da 2x oynama; daha büyük sıçrama çubuktan ileri sarmadır, izlenmiş sayılmaz
            watchedMs += delta
        }
        lastPositionMs = position
        val threshold = if (item.durationMs in 1 until VIEW_AFTER_MS) item.durationMs * 8 / 10 else VIEW_AFTER_MS
        if (!viewCounted && watchedMs >= threshold) {
            viewCounted = true
            onViewed(item)
        }
    }

    private fun arrange() {
        if (released) return
        arrangeJob?.cancel()
        arrangeJob = scope.launch {
            // Ekrandaki videonun motoru hemen lazım; komşularınki ondan sonra
            val current = current
            current?.let { decide(it) }
            assign()
            // Komşular ve VLC, ekrandaki video açıldıktan sonra hazırlanır; hepsi aynı anda
            // yapılınca ilk video geç açılıyor
            if (current != null) {
                withTimeoutOrNull(1000) { snapshotFlow { current.id in renderedIds }.first { it } }
            }
            prepareVlc()
            neighbors.forEach { decide(it) }
            assign()
        }
    }

    private suspend fun decide(item: VideoItem) {
        if (item.isPhoto || DecoderCheck.decision(item.id) != null) return
        withContext(Dispatchers.IO) { DecoderCheck.needsVlc(appContext, item) }
    }

    /** VLC'yi arka planda açar; hazır olunca ekrandaki video bekliyorsa onu oynatır. */
    private fun prepareVlc() {
        if (vlcRequested) return
        vlcRequested = true
        VlcEngine.createAsync(
            appContext,
            onReady = { engine ->
                if (released) {
                    engine.release()
                } else {
                    engine.setMuted(muted)
                    engine.setBoost(boost)
                    engine.setNormalize(normalize)
                    engine.setSpeed(speed)
                    engine.setScrubbing(rewinding)
                    engine.onEndReached = ::onVlcEndReached
                    vlc = engine
                    arrange()
                }
            },
            onFailed = {
                vlcFailed = true
                if (!released) arrange()
            },
        )
    }

    /** Videoları oynatıcılara dağıtır; zaten hazırlanmış olanlara dokunmaz. */
    private fun assign() {
        val current = current
        val allVisible = listOfNotNull(current) + neighbors
        val exoItems = allVisible.filter { !it.isPhoto && DecoderCheck.decision(it.id) == false }
        val kept = slots.filter { slot -> exoItems.any { it.id == slot.itemId } }
        val free = slots.filterNot { it in kept }.toMutableList()
        for (item in exoItems) {
            if (kept.none { it.itemId == item.id }) free.removeAt(0).load(item)
        }
        free.forEach { it.clear() }

        players = slots.mapNotNull { slot -> slot.itemId?.let { it to slot.player } }.toMap()
        val photoIds = allVisible.filter { it.isPhoto }.mapTo(HashSet()) { it.id }
        renderedIds = renderedIds.filter { it in players || it == vlcItemId }.toSet() + photoIds

        if (current != null && !current.isPhoto && DecoderCheck.decision(current.id) == true) playVlc(current) else stopVlc()
        applyPlaying()
        // Önceden hazırlanmış video: ilk karesi zaten ekranda
        if (current != null && current.id in renderedIds) OpenTimer.firstFrame(current.id, "hazır")
    }

    private fun interrupted() {
        paused = true
        applyPlaying()
        onInterrupted()
    }

    private fun applyPlaying() {
        val play = !paused && !hostPaused
        val currentId = current?.id
        // Ses önceliği ExoPlayer istemeden önce bırakılır; yoksa kendi videomuz bizi durdurmuş sayılır
        if (!play || vlcItemId == null) vlcFocus.release()
        // Önce diğerlerini durdur ki ses odağı ekrandaki videoya geçsin
        slots.filter { it.itemId != currentId || currentId == null }.forEach { it.deactivate() }
        slots.firstOrNull { currentId != null && it.itemId == currentId }?.activate(play)
        if (vlcItemId != null) {
            val allowed = play && vlcFocus.take()
            if (allowed && !vlcFocus.suspended) vlc?.resume() else vlc?.pause()
            if (play && !allowed) {
                paused = true
                onInterrupted()
            }
        }
    }

    private fun playVlc(item: VideoItem) {
        if (vlcItemId == item.id) return
        if (vlcFailed) {
            error = item.id to str(R.string.err_vlc_failed)
            return
        }
        // VLC henüz hazır değilse hazır olunca arrange() tekrar çağrılır
        val engine = vlc ?: return prepareVlc()
        stopVlc()
        vlcItemId = item.id
        // Yüzey hâlâ önceki VLC videosunun sayfasındaysa o video durunca bu sayfaya geçer
        // (bkz. stopVlc); bu video o zamana kadar hazırlanıp bekler
        val viewBusy = vlcViewItemId != null && vlcViewItemId != item.id
        if (!viewBusy) vlcViewItemId = item.id
        // Uzun video doğrudan kaldığı yerden açılır (bkz. VlcEngine.newMedia)
        val startMs = resume.get(item) ?: 0L
        val t0 = SystemClock.uptimeMillis()
        var announced = false
        engine.play(
            item.uri,
            // Otomatik geçişte VLC kendisi başa sarmasın: bitiş yakalanıp sıradakine geçilir
            stopAtEnd = autoAdvance,
            onStutter = {
                Log.i("GaleriAcilis", "ağır video: ${item.id}")
                if (heavyWarned.add(item.id)) onTooHeavy(item)
            },
            onFirstFrame = {
                renderedIds = renderedIds + item.id
                OpenTimer.firstFrame(item.id, "vlc")
                // Video bitip baştan açılınca ilk kare yeniden gelir; bilgi bir kez gösterilir
                if (startMs > 0L && !announced) {
                    announced = true
                    onResumed(item, startMs)
                    if (appContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
                        measureVlcResume(item, engine, startMs, t0)
                    }
                }
            },
            onError = { error = item.id to str(R.string.err_corrupt) },
            // Yüzey gitti: dönüşte yeni kare gelene kadar siyah ekran yerine küçük resim görünsün
            onViewLost = { renderedIds = renderedIds - item.id },
            waitForView = viewBusy,
            startMs = startMs,
        )
    }

    /** Ölçüm (debug): VLC videosu açılıştan kaç ms sonra kaldığı yerden akmaya başladı (logcat GaleriDevam) */
    private fun measureVlcResume(item: VideoItem, engine: VlcEngine, ms: Long, t0: Long) {
        scope.launch {
            // Hızlı atlamada video hedefin biraz önündeki anahtar kareden başlar: ilk görülen
            // konumdan 100 ms ilerleyince akıyor sayılır
            // (sayaç açılışta hedefi hemen gösterebiliyor; ilk değişimi bekle)
            val initial = engine.timeMs
            var first = -1L
            while (SystemClock.uptimeMillis() - t0 < 8000) {
                if (vlcItemId != item.id) return@launch
                val now = engine.timeMs
                if (first < 0L && now != initial && now > 0L) first = now
                if (first >= 0L && now > first + 100) {
                    android.util.Log.i(
                        "GaleriDevam",
                        "vlc video=${item.id} hedef=$ms başladı=$first akış=${SystemClock.uptimeMillis() - t0} ms",
                    )
                    return@launch
                }
                delay(5)
            }
        }
    }

    private fun stopVlc() {
        val id = vlcItemId ?: return
        vlc?.stop(onStopped = {
            // VLC yüzeyi bıraktı: yüzey beklemeden kaldırılabilir, VLC ile sırada bekleyen video
            // varsa onun sayfasına geçer (bu arada aynı video yeniden açıldıysa yerinde kalır)
            if (vlcViewItemId == id && vlcItemId != id) vlcViewItemId = vlcItemId
        })
        vlcItemId = null
        renderedIds = renderedIds - id
    }

    /** Bir ExoPlayer ve o an hazırladığı video */
    private inner class PlayerSlot(val player: ExoPlayer) : AnalyticsListener {
        var itemId: Long? = null
            private set
        private var item: VideoItem? = null
        private var active = false
        private var decoderName: String? = null
        private var videoFormat: Format? = null
        private var enhancer: LoudnessEnhancer? = null
        private var enhancerSessionId = C.AUDIO_SESSION_ID_UNSET
        private var dynamics: DynamicsProcessing? = null
        private var dynamicsSessionId = C.AUDIO_SESSION_ID_UNSET
        /** Çözücüsü elinden alınınca yeniden hazırlama denemesi (bkz. [onPlayerError]) */
        private var reclaimRetries = 0
        /** Ekrandan çıkan videonun başa sarılması (bkz. [deactivate]) */
        private var leaveRewindJob: Job? = null

        /** Videonun kare hızı; başlıkta yazmıyorsa 0 */
        val frameRate: Float get() = videoFormat?.frameRate ?: 0f

        /** Ekrana son çizilen karenin zamanı (µs) ve son kare aralıkları (oynatma iş parçacığından yazılır) */
        @Volatile private var lastFramePtsUs = C.TIME_UNSET
        private val frameGapsUs = LongArray(8)
        @Volatile private var frameGapIndex = 0
        /** Kare kare ileri: kaç kare daha çizilince durulacak (yalnız ana iş parçacığı) */
        private var stepsLeft = 0
        @Volatile private var stepping = false
        @Volatile private var stepFromUs = C.TIME_UNSET
        private var stepTimeoutJob: Job? = null
        private val mainHandler = Handler(android.os.Looper.getMainLooper())
        private var stepStartedAt = 0L
        @Volatile private var backSeekAt = 0L
        private val debugBuild = appContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

        private val frameListener = VideoFrameMetadataListener { ptsUs, _, _, _ ->
            val prev = lastFramePtsUs
            if (prev != C.TIME_UNSET && !stepping) {
                val gap = ptsUs - prev
                if (gap in 2_000L..150_000L) {
                    frameGapsUs[frameGapIndex % frameGapsUs.size] = gap
                    frameGapIndex++
                }
            }
            lastFramePtsUs = ptsUs
            if (backSeekAt > 0L) {
                val took = SystemClock.uptimeMillis() - backSeekAt
                backSeekAt = 0L
                android.util.Log.i("GaleriKare", "geri $took ms kare=${ptsUs / 1000}")
            }
            if (stepping && ptsUs > stepFromUs) {
                stepFromUs = ptsUs
                mainHandler.postAtFrontOfQueue { onSteppedFrame() }
            }
        }

        init {
            player.addAnalyticsListener(this)
            player.setVideoFrameMetadataListener(frameListener)
        }

        /** İki kare arası (µs): son oynatmada ölçülen en kısa aralık, yoksa başlıktaki kare hızı, yoksa 30 fps */
        private fun frameIntervalUs(): Long {
            val measured = frameGapsUs.filter { it > 0 }.minOrNull()
            if (measured != null) return measured
            val fps = frameRate.takeIf { it > 0f } ?: 30f
            return (1_000_000f / fps).roundToLong()
        }

        fun stepForward() {
            if (player.playbackState == Player.STATE_ENDED) return
            if (stepping) {
                // Arka arkaya basılınca her basış bir kare daha ilerletir
                stepsLeft++
                armStepTimeout()
                return
            }
            stepsLeft = 1
            stepFromUs = lastFramePtsUs.takeIf { it != C.TIME_UNSET } ?: (player.currentPosition * 1000L)
            stepping = true
            stepStartedAt = SystemClock.uptimeMillis()
            // Kareler ekrana ~50 ms önceden gönderiliyor; 60 fps'de durdurma yetişmeyip 2-4 kare
            // birden geçiliyordu. Adım sırasında video yavaşlatılır: iki kare arası ~90 ms olur.
            val stepSpeed = (frameIntervalUs() / 1000f / STEP_FRAME_GAP_MS).coerceIn(0.1f, 1f)
            player.setPlaybackSpeed(stepSpeed)
            // Ses varken saat sesin 80 ms'lik parçalarıyla ilerliyor ve aradaki kareler geç kalıp
            // atılıyordu (her basış ~5 kare). Adım sırasında ses izi kapalı: saat düzgün ilerler.
            setAudioDisabled(true)
            player.volume = 0f
            player.playWhenReady = true
            armStepTimeout()
        }

        fun stepBackward() {
            if (stepping) finishStep()
            val base = lastFramePtsUs.takeIf { it != C.TIME_UNSET } ?: (player.currentPosition * 1000L)
            val interval = frameIntervalUs()
            // Tam sarma hedefin üstündeki ilk kareyi gösterir: bir buçuk kare geriye sarılınca
            // tam olarak bir önceki kare gelir (kare aralığı biraz oynasa da)
            val targetUs = (base - interval * 3 / 2).coerceAtLeast(0L)
            // Kare çizilmeden yeniden basılırsa bir önceki hedeften devam edilir
            lastFramePtsUs = (base - interval).coerceAtLeast(0L)
            if (debugBuild) backSeekAt = SystemClock.uptimeMillis()
            player.seekTo(targetUs / 1000L)
        }

        private fun armStepTimeout() {
            stepTimeoutJob?.cancel()
            stepTimeoutJob = scope.launch {
                delay(STEP_TIMEOUT_MS)
                if (stepping) finishStep()
            }
        }

        private fun onSteppedFrame() {
            if (!stepping) return
            stepsLeft--
            if (debugBuild) android.util.Log.i("GaleriKare", "ileri ${SystemClock.uptimeMillis() - stepStartedAt} ms kare=${lastFramePtsUs / 1000} konum=${player.currentPosition}")
            if (stepsLeft <= 0) finishStep()
        }

        private fun setAudioDisabled(disabled: Boolean) {
            val params = player.trackSelectionParameters
            if (params.disabledTrackTypes.contains(C.TRACK_TYPE_AUDIO) == disabled) return
            player.trackSelectionParameters = params.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, disabled).build()
        }

        /** Yeni video: eski videonun kare zamanları ve yarım kalan adım unutulur */
        private fun resetFrameStep() {
            if (stepping) finishStep()
            lastFramePtsUs = C.TIME_UNSET
            frameGapsUs.fill(0L)
        }

        private fun finishStep() {
            stepping = false
            stepsLeft = 0
            stepTimeoutJob?.cancel()
            stepTimeoutJob = null
            if (!(active && !paused && !hostPaused)) player.playWhenReady = false
            player.volume = if (muted || MainActivity.testMuted) 0f else 1f
            setAudioDisabled(false)
            updateSpeed()
        }

        fun load(item: VideoItem) {
            leaveRewindJob?.cancel()
            itemId = item.id
            this.item = item
            reclaimRetries = 0
            active = false
            resetFrameStep()
            decoderName = null
            videoFormat = null
            // Önceki videonun sayfasına çizmesin; yeni videonun sayfası kendi yüzeyini bağlar
            player.clearVideoSurface()
            player.playWhenReady = false
            updateSpeed()
            updateScrubbing()
            updateRepeat()
            // Uzun video baştan değil kaldığı yerden hazırlanır: ekrana gelince atlayıp yeniden
            // çözmek ~0,6-0,9 sn duraklatıyordu (önce baştaki kare görünüp sonra atlıyordu)
            val mediaItem = MediaItem.Builder().setUri(item.uri).setMediaId(item.id.toString()).build()
            player.setMediaItem(mediaItem, startPosition())
            player.prepare()
            updateBoost()
            updateNormalize()
        }

        /** Oynatıcı ekranı kapandı: ses hemen kesilir, ağır kapatma sonraya kalır (bkz. [release]) */
        fun silence() {
            leaveRewindJob?.cancel()
            // Kapanırken gelen gecikmiş olaylar yok sayılsın (bkz. ownId)
            itemId = null
            active = false
            player.playWhenReady = false
        }

        fun clear() {
            leaveRewindJob?.cancel()
            if (itemId == null) return
            itemId = null
            item = null
            active = false
            resetFrameStep()
            updateSpeed()
            updateScrubbing()
            updateRepeat()
            updateBoost()
            updateNormalize()
            player.stop()
            player.clearMediaItems()
            player.clearVideoSurface()
        }

        fun activate(play: Boolean) {
            // Kaydırılırken geri dönüldüyse sarma hâlâ bekliyor: hemen yapılır
            if (leaveRewindJob?.isActive == true) player.seekTo(startPosition())
            leaveRewindJob?.cancel()
            if (stepping) finishStep()
            if (!active) restorePosition()
            active = true
            player.playWhenReady = play
            updateSpeed()
            updateScrubbing()
            updateRepeat()
            updateBoost()
            updateNormalize()
        }

        /** Uzun video ekrana gelince kaldığı yerden başlar */
        private fun restorePosition() {
            val item = item ?: return
            val ms = resume.get(item) ?: return
            val before = player.currentPosition
            // Zaten kaldığı yerde hazırlandıysa (bkz. [load], [deactivate]) yeniden atlamak
            // hazır kareyi çöpe atıp çözmeyi baştan başlatır; atlanmaz
            if (abs(before - ms) > RESUME_SEEK_TOLERANCE_MS) player.seekTo(ms)
            onResumed(item, ms)
            if (appContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) measureResume(item, ms, before)
        }

        /** Ölçüm: kaldığın yere gelince videonun oradan akmaya başlaması kaç ms sürdü (logcat GaleriDevam) */
        private fun measureResume(item: VideoItem, ms: Long, before: Long) {
            val t0 = SystemClock.uptimeMillis()
            scope.launch {
                while (SystemClock.uptimeMillis() - t0 < 5000) {
                    if (itemId != item.id) return@launch
                    if (player.isPlaying && player.currentPosition > ms + 100) {
                        android.util.Log.i(
                            "GaleriDevam",
                            "video=${item.id} öncesi=$before hedef=$ms akış=${SystemClock.uptimeMillis() - t0 - 100} ms",
                        )
                        return@launch
                    }
                    delay(5)
                }
            }
        }

        fun deactivate() {
            if (!active) return
            active = false
            if (stepping) finishStep()
            updateSpeed()
            updateScrubbing()
            updateRepeat()
            updateBoost()
            updateNormalize()
            player.playWhenReady = false
            // Geri dönülünce baştan başlasın; beklerken de ilk karesi görünsün. Kaydırma bitmeden
            // sarmayız: yoksa ekrandan çıkan video son anda ilk karesine atlıyor.
            leaveRewindJob?.cancel()
            leaveRewindJob = scope.launch {
                delay(REWIND_AFTER_LEAVE_MS)
                // Uzun video kaldığı yerde, kısa video başında bekler
                if (!released) player.seekTo(startPosition())
            }
        }

        /** Hazırlanırken / ekrandan çıkınca beklenecek yer: uzun videoda kaldığın yer, yoksa baş */
        private fun startPosition(): Long = item?.let { resume.get(it) } ?: 0L

        fun updateSpeed() {
            val target = if (active) speed else 1f
            if (player.playbackParameters.speed != target) {
                player.setPlaybackSpeed(target)
            }
        }

        fun updateScrubbing() {
            val target = active && rewinding
            if (player.isScrubbingModeEnabled != target) {
                player.setScrubbingModeEnabled(target)
            }
        }

        /** Ekrandaki video "bitince sonrakine geç" açıkken bir kez oynar, diğerleri başa sarar */
        fun updateRepeat() {
            val target = if (active && autoAdvance) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ONE
            if (player.repeatMode != target) player.repeatMode = target
        }

        fun updateBoost() {
            val session = player.audioSessionId
            val shouldBoost = active && boost > 0.005f && !muted && session != C.AUDIO_SESSION_ID_UNSET
            if (!shouldBoost || normalizerHandlesBoost()) {
                // Dengeleme açıkken yükseltmeyi dengeleyici yapar (bkz. [updateNormalize]): ayrı bir
                // yükseltici dengeleyiciden sonra çalışınca yüksek sesler yine patlıyordu
                if (normalizerHandlesBoost()) updateNormalize()
                runCatching { enhancer?.enabled = false }
                return
            }
            runCatching {
                if (enhancer == null || enhancerSessionId != session) {
                    enhancer?.release()
                    enhancer = LoudnessEnhancer(session)
                    enhancerSessionId = session
                }
                // Genlik (1 + boost) katına çıkar: %200'de +600 mB (~6 dB), %150'de ~+350 mB
                enhancer?.setTargetGain(boostGainMb(boost))
                enhancer?.enabled = true
            }
        }

        /**
         * Ses dengeleme (Android 9+): sıkıştırıcı yüksek sesleri bastırıp kısıkları yükseltir
         * (bkz. [setNormalizerGain]); sınırlayıcı patlamayı (cızırtıyı) önler. Böylece
         * fısıltılı ve bağırışlı videolar aşağı yukarı aynı seviyede duyulur.
         */
        fun updateNormalize() {
            if (Build.VERSION.SDK_INT < 28) return
            val session = player.audioSessionId
            val shouldRun = active && normalize && !muted && session != C.AUDIO_SESSION_ID_UNSET
            if (!shouldRun) {
                runCatching { dynamics?.enabled = false }
                return
            }
            runCatching {
                if (dynamics == null || dynamicsSessionId != session) {
                    dynamics?.release()
                    dynamics = createNormalizer(session)
                    dynamicsSessionId = session
                }
                // Ses yükseltme dengeleyicinin çıkış kazancına eklenir; sınırlayıcı en sonda kalır
                val boostDb = if (boost > 0.005f) boostGainMb(boost) / 100f else 0f
                dynamics?.let { setNormalizerGain(it, boostDb) }
                dynamics?.enabled = true
            }
            if (normalizerHandlesBoost()) runCatching { enhancer?.enabled = false }
        }

        private fun normalizerHandlesBoost(): Boolean =
            Build.VERSION.SDK_INT >= 28 && active && normalize && !muted && dynamics != null

        fun releaseEnhancer() {
            runCatching { enhancer?.release() }
            enhancer = null
            enhancerSessionId = C.AUDIO_SESSION_ID_UNSET
            runCatching { dynamics?.release() }
            dynamics = null
            dynamicsSessionId = C.AUDIO_SESSION_ID_UNSET
        }

        override fun onPlayWhenReadyChanged(eventTime: AnalyticsListener.EventTime, playWhenReady: Boolean, reason: Int) {
            val outside = reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS ||
                reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY
            // ExoPlayer dururken de önceliği elinde tutar: uygulama arkadayken açılan müzik "durduruldun"
            // der, ama zaten çalmıyorduk. Dönünce video kaldığı yerden devam etmeli
            if (active && !playWhenReady && outside && !paused && !hostPaused) interrupted()
        }

        override fun onPlaybackStateChanged(eventTime: AnalyticsListener.EventTime, state: Int) {
            if (state == Player.STATE_ENDED && active && ownId(eventTime) != null && !onEnded()) player.seekTo(0)
        }

        override fun onAudioSessionIdChanged(eventTime: AnalyticsListener.EventTime, audioSessionId: Int) {
            updateBoost()
            updateNormalize()
        }

        /**
         * Ses izi açıldı: ondan önce etkinleştirilen dengeleyici ses sunucusunda kapalı kalabiliyor
         * (VLC'de görüldü, bkz. VlcEngine.normalizerPending); iz açılınca yeniden etkinleştirilir.
         */
        override fun onAudioTrackInitialized(eventTime: AnalyticsListener.EventTime, audioTrackConfig: androidx.media3.exoplayer.audio.AudioSink.AudioTrackConfig) {
            if (Build.VERSION.SDK_INT >= 28 && dynamics?.enabled == true) runCatching { dynamics?.enabled = true }
        }

        override fun onRenderedFirstFrame(eventTime: AnalyticsListener.EventTime, output: Any, renderTimeMs: Long) {
            val id = ownId(eventTime) ?: return
            reclaimRetries = 0
            renderedIds = renderedIds + id
            if (id == current?.id) OpenTimer.firstFrame(id, "exo")
        }

        override fun onVideoSizeChanged(eventTime: AnalyticsListener.EventTime, videoSize: VideoSize) {
            val id = ownId(eventTime) ?: return
            if (videoSize.width > 0 && videoSize.height > 0) {
                aspectRatios = aspectRatios + (id to videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height)
            }
        }

        override fun onPlayerError(eventTime: AnalyticsListener.EventTime, error: PlaybackException) {
            // Telefon donanım çözücüyü başka bir işe verdi (ör. sarma önizlemesi ya da kare kaydetme
            // için kare çıkarılırken). Video bozuk değil; VLC'ye geçmek yerine biraz sonra kaldığı
            // yerden yeniden hazırlanır.
            if (error.errorCode == PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED && reclaimRetries < 5) {
                val id = ownId(eventTime) ?: return
                reclaimRetries++
                scope.launch {
                    delay(400)
                    if (!released && itemId == id) player.prepare()
                }
                return
            }
            switchToVlc(eventTime, "hata ${error.errorCodeName}")
        }

        // ExoPlayer dosyayı açıp görüntüyü çözemezse (ör. MJPEG'li eski AVI) hata vermez, siyah ekranla
        // oynar gibi durur. Görüntü kanalı var ama hiçbiri oynatılamıyorsa VLC'ye geçilir.
        override fun onTracksChanged(eventTime: AnalyticsListener.EventTime, tracks: Tracks) {
            if (ownId(eventTime) == null) return
            val video = tracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }.map { it.isSupported }
            if (videoUnplayable(video)) switchToVlc(eventTime, "görüntü çözülemiyor")
        }

        override fun onVideoDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long,
        ) {
            val id = ownId(eventTime) ?: return
            this.decoderName = decoderName
            Log.i("GaleriAcilis", "çözücü: video=$id $decoderName ($initializationDurationMs ms)")
            checkOverload(eventTime)
        }

        override fun onVideoInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: DecoderReuseEvaluation?,
        ) {
            if (ownId(eventTime) == null) return
            videoFormat = format
            checkOverload(eventTime)
        }

        // Yazılım çözücü normal hızda 4 saniyeden kısa sürede 50 kare atladıysa video takılıyor demektir
        // (2x hızda 60 Hz ekranda fazla karelerin atlanması normaldir, o sırada motor değiştirilmez)
        override fun onDroppedVideoFrames(eventTime: AnalyticsListener.EventTime, droppedFrames: Int, elapsedMs: Long) {
            val name = decoderName ?: return
            Log.i("GaleriAcilis", "atlanan kare: video=$itemId $droppedFrames kare / $elapsedMs ms, hız=$speed, çözücü=$name")
            if (speed <= 1f && !rewinding && droppedFrames >= 50 && elapsedMs < 4000 && isSoftwareDecoder(name)) {
                switchToVlc(eventTime, "yazılım çözücü kare atlıyor")
            }
        }

        // Yazılım çözücü videoyu kapasitesinin üstünde bulduysa en baştan VLC'ye geç
        private fun checkOverload(eventTime: AnalyticsListener.EventTime) {
            val name = decoderName ?: return
            val format = videoFormat ?: return
            if (isOverloadedSoftwareDecoder(name, format)) {
                switchToVlc(eventTime, "yazılım çözücüye ağır (${format.width}x${format.height})")
            }
        }

        private fun switchToVlc(eventTime: AnalyticsListener.EventTime, reason: String) {
            val id = ownId(eventTime) ?: return
            Log.i("GaleriAcilis", "VLC'ye geçiş: video=$id sebep=$reason")
            DecoderCheck.markVlc(id)
            arrange()
        }

        /**
         * Olayın ait olduğu video, bu oynatıcının şu anki videosuysa id'si. Oynatıcı yeni videoya
         * geçerken önceki videodan gecikmiş olaylar gelebiliyor; onlar yok sayılır.
         */
        private fun ownId(eventTime: AnalyticsListener.EventTime): Long? {
            if (eventTime.timeline.isEmpty) return null
            val id = eventTime.timeline.getWindow(eventTime.windowIndex, Timeline.Window()).mediaItem.mediaId.toLongOrNull()
            return id?.takeIf { it == itemId }
        }
    }
}

/** Ses dengeleyici: tek bantlı sıkıştırıcı + sınırlayıcı (bkz. PlayerSlot.updateNormalize) */
@androidx.annotation.RequiresApi(28)
internal fun createNormalizer(session: Int): DynamicsProcessing {
    val config = DynamicsProcessing.Config.Builder(
        DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION, // TIME_RESOLUTION vivo'da sesi tamamen kesiyor
        2, // kanal
        false, 0, // ön EQ yok
        true, 1, // tek bantlı sıkıştırıcı
        false, 0, // son EQ yok
        true, // sınırlayıcı
    ).build()
    return DynamicsProcessing(0, session, config).apply {
        setNormalizerGain(this, 0f)
        setLimiterAllChannelsTo(DynamicsProcessing.Limiter(true, true, 0, 5f, 120f, 10f, -1f, 0f))
    }
}

/**
 * Sıkıştırıcı: -34 dB'nin üstü 3'te 1'e bastırılır, sonra +12 dB (+ yükseltme) eklenir.
 * v1.9.3'teki sert ayar (-42 dB, 6'da 1, 5 ms atak, +22 dB, gürültü kapısı) bütün videolarda
 * sesi elektronik/metalik yapıyordu; kaliteyi bozmadan dengelemek için yumuşatıldı.
 */
@androidx.annotation.RequiresApi(28)
internal fun setNormalizerGain(dynamics: DynamicsProcessing, boostDb: Float) {
    dynamics.setMbcBandAllChannelsTo(
        0,
        DynamicsProcessing.MbcBand(
            true, 20_000f, // bütün frekanslar
            30f, 500f, // atak / bırakma (ms): hızlı olunca ses dalgası bozulup elektronik duyuluyordu
            3f, -34f, 10f, // oran, eşik (dB), diz genişliği
            -90f, 1f, // gürültü kapısı kapalı (açılıp kapanması cızırtı yapıyordu)
            0f, 12f + boostDb, // ön / son kazanç (dB)
        ),
    )
}

/** Kare kare ilerlerken sıradaki kare bu sürede gelmezse (video sonu, takılma) adım bırakılır */
private const val STEP_TIMEOUT_MS = 800L
/** Kare kare ilerlerken iki karenin arası (gerçek zamanda, ms); durdurmanın yetişmesi için */
private const val STEP_FRAME_GAP_MS = 90f

/** Bir videonun izlenmiş sayılması için oynaması gereken süre */
private const val VIEW_AFTER_MS = 5_000L

/** Ekrandan çıkan video, kaydırma bittikten sonra başa sarılır */
private const val REWIND_AFTER_LEAVE_MS = 300L

/** Oynatıcı ekranı kapandıktan sonra çözücülerin bırakılması; kareye dönüş (280 ms + ana ekranın kurulması) bitmiş olur */
private const val STOP_AFTER_CLOSE_MS = 600L

/** Oynatıcıların tamamen kapatılması; çözücüler o ana kadar bırakılmış olur, ana iş parçacığı beklemez */
private const val RELEASE_AFTER_CLOSE_MS = 1_200L
/** Kaldığın yere bu kadar yakın hazırlanan video ayrıca atlatılmaz */
private const val RESUME_SEEK_TOLERANCE_MS = 1_500L

/** Görüntü kanalı var ama ExoPlayer hiçbirini çözemiyor */
internal fun videoUnplayable(videoTracksSupported: List<Boolean>): Boolean =
    videoTracksSupported.isNotEmpty() && videoTracksSupported.none { it }

private fun isSoftwareDecoder(name: String): Boolean =
    name.startsWith("c2.android.") || name.startsWith("OMX.google.")

/**
 * ExoPlayer donanım çözücüyü açamayınca (ör. 1440x1600 donanımın 1080p sınırını aşıyor)
 * Android'in yazılım çözücüsüne düşer; o da videoyu kapasitesinin üstünde bulursa takılır.
 */
@OptIn(UnstableApi::class)
private fun isOverloadedSoftwareDecoder(name: String, format: Format): Boolean {
    if (!isSoftwareDecoder(name)) return false
    val mime = format.sampleMimeType ?: return false
    if (format.width <= 0 || format.height <= 0) return false
    val info = runCatching { MediaCodecUtil.getDecoderInfos(mime, false, false) }.getOrNull()
        ?.firstOrNull { it.name == name } ?: return false
    val frameRate = if (format.frameRate > 0) format.frameRate.toDouble() else 30.0
    return !info.isVideoSizeAndRateSupported(format.width, format.height, frameRate)
}

@OptIn(UnstableApi::class)
private fun createPlayer(context: Context): ExoPlayer {
    // H.264 ve HEVC (H.265) MP4'lerde hangi karelerin referans olmadığını (B-kare / ara katman)
    // başlığından ayrıştırır; böylece 2x hızda yetişmeyen kareler çözücüye girmeden atlanır
    val extractors = DefaultExtractorsFactory()
        .experimentalSetCodecsToParseWithinGopSampleDependencies(
            C.VIDEO_CODEC_FLAG_H264 or C.VIDEO_CODEC_FLAG_H265,
        )
    val mediaSourceFactory = DefaultMediaSourceFactory(context, extractors)

    // Bir çözücü açılamazsa (ör. donanım NO_MEMORY verirse) sıradakini denesin;
    // 2x hızlı oynatmada yüksek kare hızlı (60 fps → 120 fps) videolarda takılmayı önlemek için:
    // - Geciken referans-dışı kareleri çözücüye sokmadan düşür (500 ms geride kalıp keyframe sıçraması yapmasın)
    // - Android 14+'ta sadece referans için çözülen kareleri ekrana çizmeden geç (DECODE_ONLY)
    // - Sabit 10 ms döngüsü yerine kare zamanına göre dinamik uyanma kullan (120 fps = 8,3 ms)
    val renderers = object : DefaultRenderersFactory(context) {
        override fun buildVideoRenderers(
            context: Context,
            extensionRendererMode: Int,
            mediaCodecSelector: MediaCodecSelector,
            enableDecoderFallback: Boolean,
            eventHandler: Handler,
            eventListener: VideoRendererEventListener,
            allowedVideoJoiningTimeMs: Long,
            out: ArrayList<Renderer>,
        ) {
            val videoRenderer = object : MediaCodecVideoRenderer(
                Builder(context)
                    .setCodecAdapterFactory(codecAdapterFactory)
                    .setMediaCodecSelector(mediaCodecSelector)
                    .setAllowedJoiningTimeMs(allowedVideoJoiningTimeMs)
                    .setEnableDecoderFallback(enableDecoderFallback)
                    .setEventHandler(eventHandler)
                    .setEventListener(eventListener)
                    .setMaxDroppedFramesToNotify(MAX_DROPPED_VIDEO_FRAME_COUNT_TO_NOTIFY)
                    .experimentalSetParseAv1SampleDependencies(true)
                    .experimentalSetLateThresholdToDropDecoderInputUs(
                        DEFAULT_LATE_THRESHOLD_TO_DROP_DECODER_INPUT_US,
                    )
                    .experimentalSetEnableMediaCodecBufferDecodeOnlyFlag(true)
                    .setEnableDurationToProgressUs(true),
            ) {
                override fun getCodecOperatingRateV23(
                    playbackSpeed: Float,
                    format: Format,
                    streamFormats: Array<Format>,
                ): Float {
                    val rate = super.getCodecOperatingRateV23(playbackSpeed, format, streamFormats)
                    // Değişken kare hızlı (VFR) telefon videolarında başlıkta kare hızı yazmıyorsa
                    // super -1 döner ve donanım çözücü düşük saat hızında (30 fps) kalır; 60 fps varsay
                    val target = if (rate > 0f) rate else 60f * playbackSpeed
                    if (playbackSpeed <= 1f) return target
                    val maxSupported = codecInfo?.getMaxSupportedFrameRate(format.width, format.height) ?: -1f
                    return maxOf(target, maxSupported, 120f)
                }
            }
            out.add(videoRenderer)
        }
    }.setEnableDecoderFallback(true)

    return ExoPlayer.Builder(context, renderers)
        .setMediaSourceFactory(mediaSourceFactory)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            /* handleAudioFocus = */ true,
        )
        .setHandleAudioBecomingNoisy(true)
        .build()
        .apply {
            repeatMode = Player.REPEAT_MODE_ONE
            if (MainActivity.testMuted) volume = 0f
            // Debug sürümde oynatma olaylarını (atlanan kareler, hatalar) logcat'e yazar
            if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
                addAnalyticsListener(EventLogger())
            }
        }
}

/**
 * Ses yükseltme seviyesini (0 = %100, 1 = %200) LoudnessEnhancer kazancına (millibel) çevirir.
 * Genlik (1 + level) katına çıkar: 20·log10(1 + level) dB.
 */
internal fun boostGainMb(level: Float): Int =
    (2000 * log10(1.0 + level.coerceIn(0f, 1f))).roundToInt()

package com.celtikarda.galerireels

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.crossfade
import kotlin.concurrent.thread

class GaleriApp : Application(), SingletonImageLoader.Factory {

    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(AppLanguage.wrap(base))
    }

    override fun onCreate() {
        super.onCreate()
        Strings.use(resources)
        // Çözücü listesini ilk okumak ~250 ms sürüyor; ilk video açılırken beklemesin
        thread(name = "decoder-warmup") { DecoderCheck.warmUp() }
        // Akşam anı kontrolünün alarmı; her açılışta yeniden kurulur (vivo gibi telefonlar silebiliyor)
        MemoryAlarm.schedule(this)
    }

    // Coil, VideoThumb modelinden videoların küçük resmini çizebilsin
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(VideoThumbFetcher.Factory())
                add(VideoThumbKeyer())
            }
            .crossfade(true)
            .build()
}

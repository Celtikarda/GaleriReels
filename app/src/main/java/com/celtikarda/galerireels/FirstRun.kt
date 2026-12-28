package com.celtikarda.galerireels

/*
 * İlk açılışın kararları: izinden sonra doğrudan ilk video oynar, sorular sonraya kalır.
 * Android'e dokunmaz, FirstRunTest ile denenir.
 */

/** Oynatıcıda ilk videolarda birer kez çıkan hareket ipuçları, çıkış sırasıyla */
enum class PlayerHint { SWIPE, LIKE, SPEED }

/** Bu videoda gösterilecek ipucu. Hız ipucu fotoğrafta ve sağ kenara başka iş verilmişken çıkmaz */
fun nextHint(seen: Set<PlayerHint>, isPhoto: Boolean, speedOnRight: Boolean): PlayerHint? =
    PlayerHint.entries.firstOrNull { it !in seen }
        ?.takeIf { it != PlayerHint.SPEED || (!isPhoto && speedOnRight) }

/** Sorulmadan başlanan içerik türü; ana ekrandaki seçiciden değişir */
fun startMode(videos: Int, photos: Int): MediaMode = if (videos == 0 && photos > 0) MediaMode.PHOTOS else MediaMode.VIDEOS

/**
 * Başarımlara bakılabilir mi: eski yedek varsa önce o sorulur, yoksa yeniden kuran kullanıcıya eskiden
 * kazandıkları baştan kutlanırdı. Yeni kullanıcı klasör sorusunu beklemez.
 */
fun achievementsReady(setupCompleted: Boolean, oldBackup: Boolean): Boolean = setupCompleted || !oldBackup

/** Kayıp olsa üzülecek kadar şey birikti mi: yedek klasörü bundan önce sorulmaz */
fun worthBackingUp(likes: Int, watched: Int): Boolean = likes > 0 || watched >= 10

package app.aria

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

expect fun decodeImage(bytes: ByteArray): ImageBitmap?

/** Фото, вшитые в приложение: desktopApp/src/main/resources/avatar, androidApp/src/main/assets/avatar. */
expect fun loadBundledAvatar(name: String): ByteArray?

expect fun readFileBytes(path: String): ByteArray?

/**
 * Фото ассистентки по слотам одежды: lingerie / casual / business (jpg, png или webp).
 * Порядок поиска: своя папка пользователя (см. userDir) -> вшитые в приложение -> для business запасной слот casual.
 */
object AvatarPhotos {
    /** Растёт при reset(); Compose перечитывает фото. */
    var revision by mutableIntStateOf(0)
        private set

    private val cache = HashMap<Pair<Outfit, Int>, ImageBitmap?>()
    private val mutex = Mutex()

    fun userDir(): String = dataDir() + "/avatars"

    fun slot(o: Outfit): String = o.name.lowercase()

    fun reset() {
        revision++
    }

    suspend fun load(o: Outfit): ImageBitmap? = mutex.withLock {
        val key = o to revision
        if (cache.containsKey(key)) cache[key] else resolve(o).also { cache[key] = it }
    }

    private fun resolve(o: Outfit): ImageBitmap? {
        val chain = if (o == Outfit.BUSINESS) listOf(Outfit.BUSINESS, Outfit.CASUAL) else listOf(o)
        for (x in chain) {
            val s = slot(x)
            val bytes = listOf("jpg", "jpeg", "png", "webp")
                .firstNotNullOfOrNull { ext -> readFileBytes(userDir() + "/" + s + "." + ext) }
                ?: loadBundledAvatar("$s.jpg")
            val img = bytes?.let { decodeImage(it) }
            if (img != null) return img
        }
        return null
    }
}

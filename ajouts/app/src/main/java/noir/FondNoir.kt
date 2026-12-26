package noir

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import logcat.LogPriority
import okio.Buffer
import okio.BufferedSource
import okio.ByteString
import okio.ByteString.Companion.toByteString
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.system.ImageUtil
import tachiyomi.core.common.util.system.logcat
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.ByteArrayOutputStream
import java.util.Locale

/** Pont entre le lecteur de Komikku et [Noircisseur]. Au moindre problème, la page d'origine est affichée. */
object FondNoir {

    val actif: Preference<Boolean> by lazy {
        Injekt.get<PreferenceStore>().getBoolean("noir_fond_webtoon", true)
    }

    val libelle: String
        get() = if (Locale.getDefault().language == "fr") "Fond noir (marges blanches)" else "Black gutters"

    private const val PIXELS_MAX = 40_000_000L
    private const val CACHE_OCTETS = 32 * 1024 * 1024

    /** Pages déjà noircies, pour revenir en arrière sans recalcul. */
    private val cache = object : LruCache<ByteString, ByteArray>(CACHE_OCTETS) {
        override fun sizeOf(key: ByteString, value: ByteArray) = value.size
    }

    fun traiter(source: BufferedSource): BufferedSource {
        if (!actif.get()) return source
        return try {
            if (ImageUtil.isAnimatedAndSupported(source)) return source
            val octets = source.peek().readByteArray()
            val cle = octets.toByteString().md5()
            val resultat = cache.get(cle) ?: noircir(octets)?.also { cache.put(cle, it) }
            if (resultat != null) Buffer().write(resultat) else source
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Fond noir : page laissée telle quelle" }
            source
        } catch (e: OutOfMemoryError) {
            logcat(LogPriority.WARN) { "Fond noir : mémoire insuffisante, page laissée telle quelle" }
            source
        }
    }

    /** Une page à la fois : une longue bande occupe plusieurs dizaines de Mo. */
    @Synchronized
    private fun noircir(octets: ByteArray): ByteArray? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(octets, 0, octets.size, options)
        val w = options.outWidth
        val h = options.outHeight
        if (w <= 0 || h <= 0 || w.toLong() * h > PIXELS_MAX) return null

        options.inJustDecodeBounds = false
        options.inPreferredConfig = Bitmap.Config.ARGB_8888
        options.inMutable = true
        val bitmap = BitmapFactory.decodeByteArray(octets, 0, octets.size, options) ?: return null
        try {
            val pixels = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            if (!Noircisseur(pixels, w, h).appliquer()) return null
            bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
            val sortie = ByteArrayOutputStream(octets.size)
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 95, sortie))
            return sortie.toByteArray()
        } finally {
            bitmap.recycle()
        }
    }
}

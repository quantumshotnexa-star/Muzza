package com.maloy.muzza.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import coil.imageLoader
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Colours derived from the current artwork, used by the Pixel player style.
 *
 * Every value is a tint of the artwork's dominant colour, so the screen follows the
 * album: a deep artwork-tinted background, a slightly lifted surface, a light pill
 * for the transport buttons, a darker capsule, and a contrasting accent for the
 * central play/pause pill.
 */
data class PixelPalette(
    val background: Color,
    val surface: Color,
    val pill: Color,
    val onPill: Color,
    val capsule: Color,
    val onBackground: Color,
    val accent: Color,
    val onAccent: Color,
)

object ArtworkPalette {
    private const val MaxEntries = 8

    /** Only an average colour is needed, so a small decode is enough. */
    private const val SampleSize = 128

    private val cache = object : LruCache<String, PixelPalette>(MaxEntries) {}

    private val fallbackSeed = Color(0xFF595959)

    fun cached(url: String?): PixelPalette? =
        if (url.isNullOrEmpty()) null else cache.get(url)

    /**
     * Derives the palette for [url] once and keeps it for later, so skipping
     * through a queue does not re-extract the same artwork.
     */
    suspend fun load(context: Context, url: String?, seed: Color): PixelPalette {
        if (url.isNullOrEmpty()) return fromColors(listOf(seed, seed))

        cache.get(url)?.let { return it }

        val palette = withContext(Dispatchers.Default) {
            val bitmap = runCatching {
                (context.imageLoader.execute(
                    ImageRequest.Builder(context)
                        .data(url)
                        .size(SampleSize, SampleSize)
                        .allowHardware(false)
                        .build(),
                ).drawable as? BitmapDrawable)?.bitmap
            }.getOrNull()

            bitmap?.extractGradientColors()?.let { colors -> fromColors(colors) }
                ?: fromColors(listOf(seed, seed))
        }

        cache.put(url, palette)
        return palette
    }

    fun fromColors(colors: List<Color>): PixelPalette {
        val dominant = colors.firstOrNull() ?: fallbackSeed
        val background = lerp(dominant, Color.Black, 0.78f)
        val accent = contrastAccent(dominant)
        return PixelPalette(
            background = background,
            surface = lerp(background, dominant, 0.18f),
            pill = lerp(background, dominant, 0.46f),
            onPill = lerp(background, Color.Black, 0.45f),
            capsule = lerp(background, Color.Black, 0.55f),
            onBackground = lerp(Color.White, dominant, 0.12f),
            accent = accent,
            onAccent = lerp(Color.Black, accent, 0.16f),
        )
    }

    /**
     * A light tint of a hue away from the artwork, so the central control stands
     * out from an otherwise monotone palette (the cyan pill in the reference).
     */
    private fun contrastAccent(dominant: Color): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(dominant.toArgb(), hsv)
        hsv[0] = (hsv[0] + 150f) % 360f
        hsv[1] = (hsv[1] * 0.45f).coerceIn(0.18f, 0.34f)
        hsv[2] = (hsv[2] * 0.55f).coerceIn(0.74f, 0.88f)
        return Color(android.graphics.Color.HSVToColor(hsv))
    }
}

@Composable
fun rememberArtworkPalette(thumbnailUrl: String?): PixelPalette {
    val context = LocalContext.current
    val seed = MaterialTheme.colorScheme.primary
    val initial = remember(thumbnailUrl, seed) {
        ArtworkPalette.cached(thumbnailUrl) ?: ArtworkPalette.fromColors(listOf(seed, seed))
    }
    return produceState(initialValue = initial, key1 = thumbnailUrl, key2 = seed) {
        value = ArtworkPalette.load(context, thumbnailUrl, seed)
    }.value
}

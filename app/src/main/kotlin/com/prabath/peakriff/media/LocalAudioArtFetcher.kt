package com.prabath.peakriff.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.Size
import androidx.core.net.toUri
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.request.Options
import coil3.size.pxOrElse
import com.prabath.peakriff.core.ui.model.LocalAudioArtModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

class LocalAudioArtKeyer : Keyer<LocalAudioArtModel> {
    override fun key(data: LocalAudioArtModel, options: Options): String? {
        val id = data.contentUri?.takeIf { it.isNotBlank() }
            ?: data.artworkUri?.takeIf { it.isNotBlank() }
            ?: return null
        val bucket = if (max(options.size.width.pxOrElse { 160 }, options.size.height.pxOrElse { 160 }) > 240) "lg" else "sm"
        return "local_art:$bucket:$id"
    }
}

class LocalAudioArtFetcher(
    private val context: Context,
    private val data: LocalAudioArtModel,
    private val options: Options,
) : Fetcher {

    override suspend fun fetch(): FetchResult? = withContext(Dispatchers.IO) {
        val requested = max(
            options.size.width.pxOrElse { 160 },
            options.size.height.pxOrElse { 160 },
        )
        val targetPx = if (requested <= 240) 160 else 512
        val bitmap = loadBitmap(targetPx) ?: return@withContext null
        ImageFetchResult(
            image = bitmap.asImage(),
            isSampled = true,
            dataSource = DataSource.DISK,
        )
    }

    private fun loadBitmap(targetPx: Int): Bitmap? {
        val contentUri = data.contentUri
        if (!contentUri.isNullOrBlank() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val thumb = runCatching {
                context.contentResolver.loadThumbnail(contentUri.toUri(), Size(targetPx, targetPx), null)
            }.getOrNull()
            if (thumb != null) return thumb
        }

        val artworkUri = data.artworkUri
        if (!artworkUri.isNullOrBlank() && artworkUri.startsWith("content://")) {
            val decoded = decodeStreamSampled(artworkUri, targetPx)
            if (decoded != null) return decoded
        }

        if (!contentUri.isNullOrBlank() && contentUri.startsWith("content://")) {
            return runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, contentUri.toUri())
                    val embedded = retriever.embeddedPicture ?: return@runCatching null
                    decodeBytesSampled(embedded, targetPx)
                } finally {
                    retriever.release()
                }
            }.getOrNull()
        }
        return null
    }

    private fun decodeStreamSampled(uriString: String, targetPx: Int): Bitmap? {
        val uri = uriString.toUri()
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, targetPx)
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        }.getOrNull()
    }

    private fun decodeBytesSampled(bytes: ByteArray, targetPx: Int): Bitmap? {
        if (bytes.isEmpty()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, targetPx)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun sampleSize(width: Int, height: Int, targetPx: Int): Int {
        val longest = max(width, height)
        var sample = 1
        while (longest / (sample * 2) >= targetPx) {
            sample *= 2
        }
        return sample
    }

    class Factory(private val context: Context) : Fetcher.Factory<LocalAudioArtModel> {
        override fun create(
            data: LocalAudioArtModel,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher = LocalAudioArtFetcher(context.applicationContext, data, options)
    }
}

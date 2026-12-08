package com.mecut.track.ui.share

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.mecut.track.BuildConfig
import java.io.File

object ShareActions {
    private const val INSTAGRAM = "com.instagram.android"

    fun authority(context: Context) = "${context.packageName}.files"

    /** Writes into the app cache (exposed via FileProvider) and returns a shareable Uri. */
    fun toCacheUri(context: Context, bitmap: Bitmap, png: Boolean, name: String = "jejak"): Uri {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "$name.${if (png) "png" else "jpg"}")
        file.outputStream().use {
            bitmap.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 92, it)
        }
        return FileProvider.getUriForFile(context, authority(context), file)
    }

    fun newCameraUri(context: Context): Uri {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        return FileProvider.getUriForFile(context, authority(context), File(dir, "camera.jpg"))
    }

    fun shareGeneric(context: Context, uri: Uri, mime: String, chooserTitle: String = "Bagikan") {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, chooserTitle))
    }

    fun isInstagramInstalled(context: Context): Boolean = try {
        context.packageManager.getPackageInfo(INSTAGRAM, 0); true
    } catch (_: Exception) { false }

    /**
     * Opens the Instagram Story composer. A transparent PNG becomes a movable sticker;
     * a full image becomes the story background. Instagram expects a Facebook App ID.
     */
    fun shareToInstagramStory(context: Context, uri: Uri, asSticker: Boolean): Boolean {
        val intent = Intent("com.instagram.share.ADD_TO_STORY").apply {
            putExtra("source_application", BuildConfig.FB_APP_ID)
            if (asSticker) {
                type = "image/png"
                putExtra("interactive_asset_uri", uri)
                putExtra("top_background_color", "#2B2D31")
                putExtra("bottom_background_color", "#111214")
            } else {
                setDataAndType(uri, "image/jpeg")
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.grantUriPermission(INSTAGRAM, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return try { context.startActivity(intent); true } catch (_: ActivityNotFoundException) { false }
    }

    /** Saves into Pictures/Jejak so it can be picked later as a sticker or post. */
    fun saveToGallery(context: Context, bitmap: Bitmap, png: Boolean): Boolean = try {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "jejak_${System.currentTimeMillis()}.${if (png) "png" else "jpg"}")
            put(MediaStore.Images.Media.MIME_TYPE, if (png) "image/png" else "image/jpeg")
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Jejak")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        uri != null && context.contentResolver.openOutputStream(uri)?.use {
            bitmap.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 95, it)
        } == true
    } catch (_: Exception) { false }

    /** Decodes a user photo, honouring EXIF rotation and capping size to save memory. */
    fun loadPhoto(context: Context, uri: Uri, maxSide: Int = 2160): Bitmap? = try {
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val scale = maxSide.toFloat() / maxOf(info.size.width, info.size.height)
                if (scale < 1f) decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            }
        }
    } catch (_: Exception) { null }
}

package com.mecut.jejak

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.FileProvider
import io.flutter.plugin.common.BinaryMessenger
import io.flutter.plugin.common.MethodChannel
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.Executors

/**
 * The platform half of the share screen, ported from the Kotlin app's ShareActions: encodes the
 * image Dart rendered (JPEG needs Android's encoder), shares it, hands it to Instagram Story and
 * saves it to the gallery. The drawing itself happens in Dart (lib/share/share_renderer.dart).
 */
class ShareBridge(messenger: BinaryMessenger, private val activity: Activity) {
    private val channel = MethodChannel(messenger, "jejak/share")
    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    init {
        channel.setMethodCallHandler { call, result ->
            when (call.method) {
                "isInstagramInstalled" -> result.success(isInstagramInstalled())
                "encode" -> background(result) {
                    toCacheFile(bitmapOf(call.argument("rgba")!!, call.argument("width")!!, call.argument("height")!!),
                        png = call.argument("png")!!).absolutePath
                }
                "share" -> {
                    shareGeneric(uriOf(call.argument("path")!!), call.argument("mime")!!)
                    result.success(null)
                }
                "instagramStory" -> result.success(
                    shareToInstagramStory(uriOf(call.argument("path")!!), call.argument("asSticker")!!),
                )
                "saveToGallery" -> background(result) {
                    val png = call.argument<Boolean>("png")!!
                    val ok = saveToGallery(bitmapOf(call.argument("rgba")!!, call.argument("width")!!, call.argument("height")!!), png)
                    main.post {
                        Toast.makeText(activity, if (ok) "Tersimpan di Pictures/Jejak" else "Gagal menyimpan", Toast.LENGTH_SHORT).show()
                    }
                    ok
                }
                else -> result.notImplemented()
            }
        }
    }

    fun dispose() {
        channel.setMethodCallHandler(null)
        io.shutdown()
    }

    private fun background(result: MethodChannel.Result, work: () -> Any?) {
        io.execute {
            try {
                val value = work()
                main.post { result.success(value) }
            } catch (e: Exception) {
                main.post { result.error("share", e.message, null) }
            }
        }
    }

    /** Dart sends premultiplied RGBA, which is exactly an ARGB_8888 bitmap's memory layout. */
    private fun bitmapOf(rgba: ByteArray, width: Int, height: Int): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(ByteBuffer.wrap(rgba)) }

    private fun authority() = "${activity.packageName}.files"

    private fun uriOf(path: String): Uri = FileProvider.getUriForFile(activity, authority(), File(path))

    /** Writes into the app cache (exposed via FileProvider). */
    private fun toCacheFile(bitmap: Bitmap, png: Boolean, name: String = "jejak"): File {
        val dir = File(activity.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "$name.${if (png) "png" else "jpg"}")
        file.outputStream().use {
            bitmap.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 92, it)
        }
        bitmap.recycle()
        return file
    }

    private fun shareGeneric(uri: Uri, mime: String, chooserTitle: String = "Bagikan") {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        activity.startActivity(Intent.createChooser(send, chooserTitle))
    }

    private fun isInstagramInstalled(): Boolean = try {
        activity.packageManager.getPackageInfo(INSTAGRAM, 0); true
    } catch (_: Exception) { false }

    /**
     * Opens the Instagram Story composer. A transparent PNG becomes a movable sticker;
     * a full image becomes the story background. Instagram expects a Facebook App ID.
     */
    private fun shareToInstagramStory(uri: Uri, asSticker: Boolean): Boolean {
        val intent = Intent("com.instagram.share.ADD_TO_STORY").apply {
            putExtra("source_application", FB_APP_ID)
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
        activity.grantUriPermission(INSTAGRAM, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return try { activity.startActivity(intent); true } catch (_: ActivityNotFoundException) { false }
    }

    /** Saves into Pictures/Jejak so it can be picked later as a sticker or post. */
    private fun saveToGallery(bitmap: Bitmap, png: Boolean): Boolean = try {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "jejak_${System.currentTimeMillis()}.${if (png) "png" else "jpg"}")
            put(MediaStore.Images.Media.MIME_TYPE, if (png) "image/png" else "image/jpeg")
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Jejak")
        }
        val uri = activity.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        uri != null && activity.contentResolver.openOutputStream(uri)?.use {
            bitmap.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 95, it)
        } == true
    } catch (_: Exception) {
        false
    } finally {
        bitmap.recycle()
    }

    private companion object {
        const val INSTAGRAM = "com.instagram.android"

        /** Same as the Kotlin app's BuildConfig.FB_APP_ID: empty until a Facebook app is registered. */
        const val FB_APP_ID = ""
    }
}

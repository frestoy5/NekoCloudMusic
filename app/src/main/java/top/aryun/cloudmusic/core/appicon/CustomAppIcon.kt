package top.aryun.cloudmusic.core.appicon

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import top.aryun.cloudmusic.AppHostActivity
import top.aryun.cloudmusic.R
import java.io.File
import java.io.IOException
import kotlin.math.min

/**
 * 自选应用图标（移植自 NeriPlayer 的 CustomIconImage / CustomIconShortcut）。
 *
 * Android 只能把安装包里的资源用作桌面应用图标，所以自选图片改用固定快捷方式
 * 放到桌面；内置图标仍由 Activity alias 切换。图片先裁成正方形并加一圈镜像出血，
 * 避免自适应图标裁切时露出四周底色。
 */
internal object CustomAppIcon {
    private const val DIRECTORY = "app_icon"
    private const val FILE_NAME = "custom_icon.jpg"
    private const val SHORTCUT_ID = "custom_app_icon"
    private const val MAX_SOURCE_PX = 2048
    private const val VISIBLE_PX = 512
    private const val BLEED_RATIO = 0.25f
    private const val JPEG_QUALITY = 92

    fun imageFile(context: Context): File =
        File(File(context.filesDir, DIRECTORY), FILE_NAME)

    fun hasImage(context: Context): Boolean = imageFile(context).isFile

    /** 把相册选图裁成 512 可见正方形并保存；返回是否成功。 */
    fun saveFromUri(context: Context, uri: Uri): Boolean = runCatching {
        val source = decode(context, uri)
        val visible = centerSquare(source, VISIBLE_PX)
        if (source != visible) source.recycle()
        val target = imageFile(context)
        target.parentFile?.mkdirs()
        val ok = target.outputStream().use {
            visible.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it)
        }
        visible.recycle()
        if (!ok) throw IOException("Cannot encode custom icon")
    }.isSuccess

    fun loadVisibleBitmap(context: Context): Bitmap? = runCatching {
        imageFile(context).takeIf(File::isFile)?.let { android.graphics.BitmapFactory.decodeFile(it.path) }
    }.getOrNull()

    /** 给自适应快捷方式用的位图：中央可见区域 + 周围各 25% 镜像出血。 */
    fun shortcutBitmap(context: Context): Bitmap? {
        val visible = loadVisibleBitmap(context) ?: return null
        return runCatching { withBleed(visible) }.getOrNull()?.also { visible.recycle() }
    }

    /** 已有固定快捷方式就更新，没有时请求系统添加；返回系统是否接受请求。 */
    fun requestPinOrUpdate(context: Context, bitmap: Bitmap): Boolean {
        val pinned = runCatching {
            ShortcutManagerCompat.getShortcuts(context, ShortcutManagerCompat.FLAG_MATCH_PINNED)
                .any { it.id == SHORTCUT_ID }
        }.getOrDefault(false)
        if (pinned) return updatePinned(context, bitmap)
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return false
        val shortcut = build(context, bitmap) ?: return false
        return runCatching { ShortcutManagerCompat.requestPinShortcut(context, shortcut, null) }
            .getOrDefault(false)
    }

    /** 只更新已经固定到桌面的自选图标快捷方式。 */
    fun updatePinned(context: Context, bitmap: Bitmap): Boolean {
        val pinned = runCatching {
            ShortcutManagerCompat.getShortcuts(context, ShortcutManagerCompat.FLAG_MATCH_PINNED)
                .any { it.id == SHORTCUT_ID }
        }.getOrDefault(false)
        if (!pinned) return false
        val shortcut = build(context, bitmap) ?: return false
        return runCatching { ShortcutManagerCompat.updateShortcuts(context, listOf(shortcut)) }
            .getOrDefault(false)
    }

    private fun build(context: Context, bitmap: Bitmap): ShortcutInfoCompat? = runCatching {
        ShortcutInfoCompat.Builder(context, SHORTCUT_ID)
            .setShortLabel(context.getString(R.string.app_name))
            .setLongLabel(context.getString(R.string.app_name))
            .setIcon(IconCompat.createWithAdaptiveBitmap(bitmap))
            .setIntent(
                Intent(context, AppHostActivity::class.java)
                    .setAction(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER),
            )
            .build()
    }.getOrNull()

    private fun decode(context: Context, uri: Uri): Bitmap =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            decodeApi28(context, uri)
        } else {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                ?: throw IOException("Cannot decode custom app icon")
        }

    @android.annotation.TargetApi(Build.VERSION_CODES.P)
    private fun decodeApi28(context: Context, uri: Uri): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val longest = maxOf(info.size.width, info.size.height)
            val scale = MAX_SOURCE_PX.toFloat() / longest
            if (scale < 1f) {
                decoder.setTargetSize(
                    (info.size.width * scale).toInt().coerceAtLeast(1),
                    (info.size.height * scale).toInt().coerceAtLeast(1),
                )
            }
        }

    private fun centerSquare(source: Bitmap, size: Int): Bitmap {
        val side = min(source.width, source.height)
        val left = (source.width - side) / 2
        val top = (source.height - side) / 2
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        Canvas(output).apply {
            drawColor(Color.WHITE)
            drawBitmap(
                source,
                Rect(left, top, left + side, top + side),
                Rect(0, 0, size, size),
                Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG),
            )
        }
        return output
    }

    private fun withBleed(visible: Bitmap): Bitmap {
        val inset = VISIBLE_PX * BLEED_RATIO
        val side = (VISIBLE_PX + inset * 2).toInt()
        val output = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val shader = BitmapShader(visible, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR).apply {
            setLocalMatrix(Matrix().apply { setTranslate(inset, inset) })
        }
        Canvas(output).drawPaint(Paint().apply { this.shader = shader })
        return output
    }
}

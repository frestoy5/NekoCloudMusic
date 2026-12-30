package top.aryun.cloudmusic.ui.screen

import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Build
import android.util.Rational
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.util.PictureInPictureState

@Composable
internal fun rememberVideoPip(
    player: Player,
    size: VideoSize,
    bounds: Rect?,
    autoEnter: Boolean,
): (() -> Unit)? {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, player) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) player.pause()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val activity = LocalActivity.current as? ComponentActivity ?: return null
    val supported = remember(activity) {
        activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }
    if (!supported) return null
    val params = remember(size, bounds, autoEnter) {
        val ratio = if (size.height > 0 && size.width > 0) {
            size.width * size.pixelWidthHeightRatio / size.height
        } else 16f / 9f
        PictureInPictureParams.Builder().apply {
            setAspectRatio(Rational((ratio.coerceIn(0.42f, 2.38f) * 1000).toInt(), 1000))
            if (bounds != null && !bounds.isEmpty) {
                val crop = Rect(bounds)
                val dx = ((bounds.width() - bounds.height() * ratio) / 2).toInt().coerceAtLeast(0)
                val dy = ((bounds.height() - bounds.width() / ratio) / 2).toInt().coerceAtLeast(0)
                crop.inset(dx, dy)
                if (!crop.isEmpty) setSourceRectHint(crop)
            }
            if (Build.VERSION.SDK_INT >= 31) {
                setAutoEnterEnabled(autoEnter)
                setSeamlessResizeEnabled(true)
            }
        }.build()
    }
    val enter = {
        if (!activity.isInPictureInPictureMode &&
            !runCatching { activity.enterPictureInPictureMode(params) }.getOrDefault(false)
        ) {
            Toast.makeText(activity, R.string.video_pip_failed, Toast.LENGTH_SHORT).show()
        }
    }
    if (Build.VERSION.SDK_INT >= 31) {
        LaunchedEffect(activity, params, PictureInPictureState.isInPip) {
            if (!activity.isInPictureInPictureMode) {
                runCatching { activity.setPictureInPictureParams(params) }
            }
        }
        DisposableEffect(activity) {
            onDispose {
                runCatching {
                    activity.setPictureInPictureParams(
                        PictureInPictureParams.Builder().setAutoEnterEnabled(false).build(),
                    )
                }
            }
        }
    } else if (autoEnter) {
        val latest = rememberUpdatedState(enter)
        DisposableEffect(activity, player) {
            val listener = Runnable { if (player.isPlaying) latest.value() }
            activity.addOnUserLeaveHintListener(listener)
            onDispose { activity.removeOnUserLeaveHintListener(listener) }
        }
    }
    return enter
}

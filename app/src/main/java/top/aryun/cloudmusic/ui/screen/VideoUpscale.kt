package top.aryun.cloudmusic.ui.screen

import android.content.Context
import android.opengl.GLES20
import android.widget.Toast
import androidx.media3.common.PlaybackException
import androidx.media3.common.GlObjectsProvider
import androidx.media3.common.GlTextureInfo
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.exoplayer.ExoPlayer
import top.aryun.cloudmusic.R
import kotlin.math.roundToInt

internal data class VideoResume(val position: Long, val playing: Boolean)

internal fun ExoPlayer.recoverUpscale(context: Context, error: PlaybackException): VideoResume? {
    if (error.errorCode != PlaybackException.ERROR_CODE_VIDEO_FRAME_PROCESSING_FAILED &&
        error.errorCode != PlaybackException.ERROR_CODE_VIDEO_FRAME_PROCESSOR_INIT_FAILED
    ) return null
    Toast.makeText(context, R.string.video_upscale_failed, Toast.LENGTH_SHORT).show()
    return VideoResume(currentPosition, playWhenReady)
}

internal fun videoScale(width: Int, height: Int): Float {
    val longSide = maxOf(width, height)
    val shortSide = minOf(width, height)
    if (shortSide <= 0) return 1f
    return minOf(2f, 1920f / longSide, 1080f / shortSide).coerceAtLeast(1f)
}

internal object VideoUpscale : GlEffect {
    override fun isNoOp(inputWidth: Int, inputHeight: Int) = videoScale(inputWidth, inputHeight) == 1f

    override fun toGlShaderProgram(context: Context, useHdr: Boolean) = try {
        UpscaleProgram(context, useHdr)
    } catch (e: Exception) {
        throw VideoFrameProcessingException(e)
    }
}

internal class UpscaleProgram(context: Context, hdr: Boolean) : BaseGlShaderProgram(hdr, 1) {
    private var forwarded: GlTextureInfo? = null
    private val program = GlProgram(context, "video/upscale.vert", "video/upscale.frag").apply {
        setBufferAttribute("position", GlUtil.getNormalizedCoordinateBounds(), 4)
    }

    override fun queueInputFrame(provider: GlObjectsProvider, input: GlTextureInfo, presentationTimeUs: Long) {
        if (VideoUpscale.isNoOp(input.width, input.height)) {
            forwarded = input
            outputListener.onOutputFrameAvailable(input, presentationTimeUs)
        } else {
            super.queueInputFrame(provider, input, presentationTimeUs)
        }
    }

    override fun releaseOutputFrame(outputTexture: GlTextureInfo) {
        if (outputTexture === forwarded) {
            forwarded = null
            inputListener.onInputFrameProcessed(outputTexture)
            inputListener.onReadyToAcceptInputFrame()
        } else {
            super.releaseOutputFrame(outputTexture)
        }
    }

    override fun flush() {
        forwarded = null
        super.flush()
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        val scale = videoScale(inputWidth, inputHeight)
        program.setFloatsUniform("resolution", floatArrayOf(inputWidth.toFloat(), inputHeight.toFloat()))
        program.setFloatsUniform("texel", floatArrayOf(1f / inputWidth, 1f / inputHeight))
        return Size((inputWidth * scale).roundToInt(), (inputHeight * scale).roundToInt())
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            program.use()
            program.setSamplerTexIdUniform("source", inputTexId, 0)
            program.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        try {
            program.delete()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        } finally {
            super.release()
        }
    }
}

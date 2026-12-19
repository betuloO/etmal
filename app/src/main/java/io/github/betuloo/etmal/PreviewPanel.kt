// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Shader
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout

/**
 * Preview row at the top of the settings page: the whole dial on the left, the magnifier on the right
 * (area around 12, about 4×: accent, outline, marker). Both are drawn at the widget's size [sizeDp],
 * so numerals and texts appear as in the widget.
 */
internal class PreviewPanel(private val context: Context, private val night: Boolean, private val sizeDp: Float) {
    private val preview = ImageView(context).apply {
        contentDescription = context.getString(R.string.preview_desc)
        scaleType = ImageView.ScaleType.FIT_CENTER
    }
    private val magnifier = ImageView(context).apply {
        contentDescription = context.getString(R.string.magnifier_desc)
        scaleType = ImageView.ScaleType.FIT_CENTER
    }

    val view: LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(dp(16), dp(12), dp(16), dp(8))
        addView(preview, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        addView(magnifier, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
            leftMargin = dp(12)
        })
    }

    private fun dp(v: Int) = (v * context.resources.displayMetrics.density).toInt()

    /** Redraws preview and magnifier. */
    fun refresh(cfg: WidgetConfig) {
        val px = (HEIGHT_DP * context.resources.displayMetrics.density).toInt()
        try {
            preview.setImageBitmap(ClockWidgetProvider.renderNow(context, px, sizeDp, cfg))
            magnifier.setImageBitmap(roundMagnifier(ClockWidgetProvider.renderNow(context, px, sizeDp, cfg, magnifier = true)))
        } catch (e: Exception) {
            // the preview is only an aid; errors here must not disturb the page
        }
    }

    /** Cuts the magnifier image into a circle: dark background (in case it is outside the dial) and a thin ring. */
    private fun roundMagnifier(src: Bitmap): Bitmap {
        val size = src.width.toFloat()
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = size / 2f
        p.color = Color.rgb(0x2A, 0x2C, 0x30)
        c.drawCircle(r, r, r - 2f, p)
        p.shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        c.drawCircle(r, r, r - 2f, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3f
        p.color = if (night) Color.rgb(0x90, 0x90, 0x90) else Color.rgb(0x70, 0x70, 0x70)
        c.drawCircle(r, r, r - 2f, p)
        return out
    }

    companion object {
        /** Height of the preview in dp. */
        const val HEIGHT_DP = 150
    }
}
